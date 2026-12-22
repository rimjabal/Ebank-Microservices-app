#!/usr/bin/env python3
"""Demo script for the E-Bank Suite V2: secured credit requests on two channels.

It plays, through the API only, the scenario asked in the brief:
  * the same client deposits one request from the "Angular" channel (REST + Keycloak token)
    and one from the "Telegram" channel (MCP tool, as the chatbot does);
  * the advisor processes the Telegram one;
  * the API refuses what each role is not allowed to do (403);
  * a duplicated decision event produces a single notification.

Usage:
    python docs/demo/credit-demo.py            # REST through the API Gateway (9999)
    python docs/demo/credit-demo.py --direct   # REST straight to credit-service (8059)

Requires: docker compose up -d (Keycloak + Kafka), discovery-service, credit-service
and gateway-service. Python 3 only, no third-party package.
"""

import argparse
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

GREEN = "\033[92m"
BLUE = "\033[94m"
RESET = "\033[0m"


def title(text):
    print(f"\n{BLUE}=== {text} ==={RESET}")


def show(label, value):
    print(f"{label}: {json.dumps(value, ensure_ascii=False, indent=2)}")


def request(url, method="GET", payload=None, headers=None):
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    req = urllib.request.Request(url, data=data, method=method,
                                 headers={"Content-Type": "application/json",
                                          "Accept": "application/json, text/event-stream",
                                          **(headers or {})})
    try:
        with urllib.request.urlopen(req, timeout=15) as response:
            body = response.read().decode("utf-8")
            session = response.headers.get("Mcp-Session-Id")
            if "text/event-stream" in response.headers.get("Content-Type", ""):
                lines = [line[5:].strip() for line in body.splitlines() if line.startswith("data:")]
                body = lines[-1] if lines else ""
            return response.status, (json.loads(body) if body.strip() else {}), session
    except urllib.error.HTTPError as error:
        body = error.read().decode("utf-8")
        try:
            body = json.loads(body)
        except ValueError:
            pass
        return error.code, body, None


def wait_for(url, name):
    for _ in range(60):
        try:
            request(url)
            print(f"{GREEN}OK{RESET} {name} ({url})")
            return
        except Exception:
            time.sleep(1)
    print(f"ERROR: {name} is not reachable at {url}")
    sys.exit(1)


class McpClient:
    def __init__(self, url):
        self.url = url
        self.session = None
        self.counter = 0

    def call(self, method, params=None, notify=False):
        self.counter += 1
        payload = {"jsonrpc": "2.0", "method": method}
        if not notify:
            payload["id"] = self.counter
        if params is not None:
            payload["params"] = params
        headers = {"Mcp-Session-Id": self.session} if self.session else {}
        status, body, session = request(self.url, "POST", payload, headers)
        if session:
            self.session = session
        return body

    def initialize(self):
        body = self.call("initialize", {
            "protocolVersion": "2025-06-18",
            "capabilities": {},
            "clientInfo": {"name": "demo-prof", "version": "1"},
        })
        self.call("notifications/initialized", notify=True)
        return body

    def tools(self):
        return [tool["name"] for tool in
                self.call("tools/list", {}).get("result", {}).get("tools", [])]

    def tool(self, name, arguments):
        print("JSON-RPC tools/call params:")
        show("  ", {"name": name, "arguments": arguments})
        return self.call("tools/call", {"name": name, "arguments": arguments})

    def submit(self, chat_id, amount, duration):
        return self.tool("submitCreditRequest",
                         {"telegramChatId": str(chat_id), "amount": amount, "durationMonths": duration})

    def link(self, chat_id, code):
        return self.tool("linkTelegramAccount", {"telegramChatId": str(chat_id), "code": code})


def extract_reference(mcp_result):
    """MCP text content contains the JSON serialized CreditRequest."""
    def find(node):
        if isinstance(node, dict):
            if "reference" in node:
                return node["reference"]
            for value in node.values():
                found = find(value)
                if found:
                    return found
        elif isinstance(node, list):
            for value in node:
                found = find(value)
                if found:
                    return found
        elif isinstance(node, str):
            try:
                return find(json.loads(node))
            except ValueError:
                return None
        return None
    return find(mcp_result)


KEYCLOAK_TOKEN_URL = "http://localhost:8080/realms/ebank-realm/protocol/openid-connect/token"


def login(username, password="1234"):
    """Password grant on the public Angular client: handy to get a token without a browser."""
    form = urllib.parse.urlencode({"grant_type": "password", "client_id": "ebank-angular",
                                   "username": username, "password": password}).encode("utf-8")
    req = urllib.request.Request(KEYCLOAK_TOKEN_URL, data=form, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=15) as response:
            token = json.loads(response.read().decode("utf-8"))["access_token"]
    except Exception as error:
        print(f"ERROR: cannot log in as {username} on Keycloak ({error}).")
        print("Start it with: docker compose up -d   (and wait for the realm import)")
        sys.exit(1)
    print(f"{GREEN}OK{RESET} jeton Keycloak obtenu pour {username}")
    return {"Authorization": "Bearer " + token}


def expect(status, expected, what):
    mark = f"{GREEN}OK{RESET}" if status == expected else "!! INATTENDU"
    print(f"{mark} HTTP {status} (attendu : {expected}) - {what}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--direct", action="store_true",
                        help="call credit-service on port 8059 instead of the API Gateway")
    parser.add_argument("--chat-id", default="12345", help="simulated Telegram chat id (default: 12345)")
    args = parser.parse_args()

    api = "http://localhost:8059" if args.direct else "http://localhost:9999/CREDIT-SERVICE"
    mcp_url = "http://localhost:8059/mcp"
    chat_id = args.chat_id

    print(f"API REST : {api}")
    print(f"MCP      : {mcp_url}")

    title("0. Services et connexions Keycloak")
    wait_for("http://localhost:8059/actuator/health", "credit-service")
    client1 = login("client1")
    client2 = login("client2")
    advisor = login("conseiller1")
    if not args.direct:
        # Dynamic Eureka routes only appear after the service has registered.
        for _ in range(60):
            try:
                status, _, _ = request(f"{api}/api/credits/mine", headers=client1)
                if status == 200:
                    print(f"{GREEN}OK{RESET} route CREDIT-SERVICE disponible dans le gateway")
                    break
            except Exception:
                pass
            time.sleep(1)
        else:
            print("ERROR: CREDIT-SERVICE route not available in the gateway (check Eureka).")
            sys.exit(1)

    title("1. Sans jeton : l'API refuse")
    status, _, _ = request(f"{api}/api/credits/mine")
    expect(status, 401, "appel sans jeton")

    title("2. Lier le chat Telegram a l'identite du client (code a usage unique)")
    status, code, _ = request(f"{api}/api/credits/telegram-link/code", "POST", {}, client1)
    expect(status, 200, "client1 genere un code depuis sa session authentifiee")
    show("Code", code)
    mcp = McpClient(mcp_url)
    init = mcp.initialize()
    print("MCP serverInfo:", init.get("result", {}).get("serverInfo"))
    print("Outils exposes:", mcp.tools())
    show("Reponse MCP linkTelegramAccount", mcp.link(chat_id, code.get("code", "")))

    title("3a. Depot CANAL ANGULAR (REST + jeton de client1)")
    status, angular_request, _ = request(f"{api}/api/credits", "POST",
                                         {"amount": 12000, "durationMonths": 36}, client1)
    expect(status, 200, "depot Angular")
    show("Demande Angular", angular_request)

    title("3b. Depot CANAL TELEGRAM (outil MCP submitCreditRequest)")
    mcp_result = mcp.submit(chat_id, 15000, 24)
    show("Reponse MCP", mcp_result)
    telegram_ref = extract_reference(mcp_result)
    assert telegram_ref, "No reference returned by the MCP tool"

    title("4. Espace client : les deux demandes sont au meme endroit")
    status, mine, _ = request(f"{api}/api/credits/mine", headers=client1)
    expect(status, 200, "client1 lit ses demandes")
    show("Mes demandes", mine)
    assert len(mine) >= 2

    title("5. Droits appliques cote serveur")
    status, _, _ = request(f"{api}/api/credits/mine/{telegram_ref}", headers=client2)
    expect(status, 403, "client2 tente de lire la demande de client1")
    status, _, _ = request(f"{api}/api/credits/stats", headers=client1)
    expect(status, 403, "un client tente d'ouvrir le tableau de bord")
    status, _, _ = request(f"{api}/api/credits/{telegram_ref}/decision", "POST",
                           {"decision": "ACCEPTEE"}, client1)
    expect(status, 403, "un client tente de prendre une decision")
    status, _, _ = request(f"{api}/api/credits", headers=client1)
    expect(status, 403, "un client tente de lister toutes les demandes")

    title("6. Le conseiller traite la demande issue de Telegram")
    status, error, _ = request(f"{api}/api/credits/{telegram_ref}/decision", "POST",
                               {"decision": "REFUSEE", "motif": "  "}, advisor)
    expect(status, 400, "refus sans motif")
    status, decided, _ = request(f"{api}/api/credits/{telegram_ref}/decision", "POST",
                                 {"decision": "REFUSEE", "motif": "Revenus insuffisants"}, advisor)
    expect(status, 200, "refus avec motif")
    show("Demande traitee", decided)
    status, error, _ = request(f"{api}/api/credits/{telegram_ref}/decision", "POST",
                               {"decision": "ACCEPTEE"}, advisor)
    expect(status, 409, "seconde decision : la premiere est conservee")

    title("7. Tableau de bord conseiller")
    status, stats, _ = request(f"{api}/api/credits/stats", headers=advisor)
    expect(status, 200, "le conseiller lit les indicateurs")
    show("Statistiques", stats)

    title("8. Extension Notifications : evenement duplique, une seule notification")
    for _ in range(2):
        status, _, _ = request(f"{api}/api/credits/{telegram_ref}/decision/replay", "POST", {}, advisor)
        expect(status, 200, "le meme evenement de decision est renvoye")
    time.sleep(3)
    status, notifications, _ = request(f"{api}/api/notifications/mine",
                                       headers=client1)
    expect(status, 200, "client1 lit ses notifications")
    matching = [n for n in notifications if n.get("reference") == telegram_ref]
    show("Notifications pour " + telegram_ref, matching)
    print(f"-> {len(matching)} notification (attendu : 1) pour un evenement recu "
          f"{matching[0].get('deliveryCount') if matching else '?'} fois")

    title("9. Chat Telegram non lie = demande refusee")
    unlinked = mcp.submit("chat-jamais-lie", 5000, 12)
    show("Reponse MCP (isError attendu)", unlinked)

    print(f"\n{GREEN}DEMO TERMINEE{RESET} - reference Telegram : {telegram_ref}")


if __name__ == "__main__":
    main()
