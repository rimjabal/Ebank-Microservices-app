# EBank Microservices App

> A Spring Boot 4 / Spring Cloud microservices banking demo: API gateway, Keycloak security, credit requests on two channels (Angular and Telegram through MCP), real-time analytics with Kafka Streams, and an AI chatbot (Spring AI + MCP + OpenAI).

This repository is an educational JEE project (`tp-jee`) built incrementally as a Maven multi-module project. The first part covers service discovery, gateway routing, OpenFeign + Resilience4j, MCP tools and a streaming chatbot. **Suite V2** adds the credit microservice, Kafka analytics, Keycloak / OAuth 2.0 security, the advisor dashboards and the *Notifications* extension.

Step-by-step demonstration guide: [docs/DEMO-CREDIT.md](docs/DEMO-CREDIT.md). Requirement tracking: [CHECKLIST.md](CHECKLIST.md).

---

## Table of contents

- [Architecture](#architecture)
- [Tech stack](#tech-stack)
- [Services and ports](#services-and-ports)
- [Prerequisites](#prerequisites)
- [Getting started](#getting-started)
- [Demo accounts](#demo-accounts)
- [Scenarios to test](#scenarios-to-test)
- [Security model](#security-model)
- [API reference](#api-reference)
- [Kafka topics and analytics](#kafka-topics-and-analytics)
- [Notifications extension](#notifications-extension)
- [How the AI chatbot works](#how-the-ai-chatbot-works)
- [Testing](#testing)
- [Project structure](#project-structure)
- [Limitations](#limitations)
- [Screenshots](#screenshots)

---

## Architecture

```mermaid
flowchart LR
    KC["Keycloak<br/>realm ebank-realm<br/>:8080"]

    subgraph SPA["Angular :4200"]
        CL["Client"]
        CO["Conseiller"]
    end

    GW(("API Gateway<br/>:9999"))
    EU["Discovery Service<br/>Eureka :8761"]

    CS["Customer Service<br/>:8056"]
    ES["Ebank Service<br/>:8057"]
    CR["Crédit Service<br/>:8059"]
    DB[("BD Crédit<br/>H2 credits-db")]
    AN["Analytics Service<br/>Kafka Streams :8060"]
    K{{"Kafka :9092"}}

    TG["Telegram"]
    BOT["Chatbot IA<br/>ebank-bot :8058"]
    LLM(["LLM OpenAI"])

    KC -. "1 login OIDC + PKCE" .-> SPA
    KC -. "clés publiques JWT" .-> GW
    SPA -- "2 REST + Bearer token" --> GW
    EU -. "routes dynamiques" .-> GW

    GW --> CS
    GW --> ES
    GW -- "dépôt Angular<br/>POST /api/credits" --> CR
    GW --> AN
    GW --> BOT
    ES <--> CS
    CR --> DB

    ES -- "bank-operations" --> K
    K -- "Kafka Streams" --> AN
    CR -- "credit-decisions" --> K
    K -- "notifications" --> CR

    TG <-- "Bot API" --> BOT
    BOT <--> LLM
    BOT -- "dépôt Telegram<br/>MCP submitCreditRequest" --> CR
    BOT -- "MCP" --> CS
    BOT -- "MCP" --> ES
```

The two deposit paths:

1. **Angular.** The client logs in on Keycloak (OpenID Connect, authorization code + PKCE). The SPA sends `POST /CREDIT-SERVICE/api/credits` to the gateway with the access token. The gateway checks the token and forwards it; `credit-service` checks it again, requires the role `CLIENT`, and takes the customer identity **from the token**.
2. **Telegram through MCP.** The client first associates his Telegram chat with his identity: the Angular page *Lier Telegram* (authenticated) displays a one-time code, which he sends to the bot (`/link 123456`). Later, `/credit` collects the amount and the duration, shows a recap and waits for an explicit `oui`. Only then does the bot call the MCP tool `submitCreditRequest`; `credit-service` resolves the customer from the chat id and returns the reference.

Both paths end in the same service, the same validation and the same table, so every request shows up in the client's Angular space and in the advisor dashboard.

---

## Tech stack

| Area | Technology |
|---|---|
| Language / build | Java 21, Maven multi-module |
| Framework | Spring Boot 4.1.2, Spring Cloud 2025.1.4 (Eureka, Gateway, OpenFeign, Resilience4j) |
| Security | Keycloak 26 (OpenID Connect), Spring Security OAuth 2.0 resource server, `keycloak-js` |
| Messaging | Apache Kafka 3.9 (KRaft), Spring for Apache Kafka, Kafka Streams |
| AI | Spring AI 2.0.1 (ChatClient, ChatMemory, MCP server and client), OpenAI `gpt-4o` |
| Data | Spring Data JPA + H2 in memory (one database per service) |
| Front end | Angular 21 (standalone components, signals), Bootstrap 5.3, ngx-markdown |
| Integrations | Telegram long-polling bot, Discord bot |

<img width="1130" height="836" alt="Capture d&#39;écran 2026-11-24 145815" src="https://github.com/user-attachments/assets/9b9e5c44-00ee-49da-acff-0373342f4dff" />

---

## Services and ports

| Module | Port | Responsibility |
|---|---|---|
| Keycloak (Docker) | 8080 | Identity provider, realm `ebank-realm`, roles `CLIENT` and `CONSEILLER` |
| Kafka (Docker) | 9092 | Topics `bank-operations` and `credit-decisions` |
| `discovery-service` | 8761 | Eureka registry |
| `customer-service` | 8056 | Customers REST API, H2 `customers-db`, MCP server |
| `ebank-service` | 8057 | Accounts and **operations**, H2 `accounts-db`, publishes `bank-operations`, MCP server |
| `credit-service` | 8059 | Credit requests, Telegram link, notifications, H2 `credits-db`, MCP tools |
| `analytics-service` | 8060 | Kafka Streams aggregation of operations, dashboard API |
| `ebank-bot` | 8058 | AI agent, Telegram credit flow, Discord bot |
| `gateway-service` | 9999 | Single entry point, token validation, Eureka routes, CORS for `http://localhost:4200` |
| `angular-front` | 4200 | SPA: client space, advisor space, dashboards |

Useful URLs: Eureka <http://localhost:8761>, Keycloak admin console <http://localhost:8080> (`admin` / `admin`), Swagger of the credit API <http://localhost:8059/swagger-ui/index.html>, H2 console <http://localhost:8059/h2-console> (`jdbc:h2:mem:credits-db`, user `sa`, empty password).

---

## Prerequisites

- JDK 21 and Maven 3.9+
- Node.js 20+ and npm 10+
- Docker Desktop (for Keycloak and Kafka)
- Only for `ebank-bot`: an OpenAI API key, a Telegram bot token and a Discord bot token

---

## Getting started

### 1. Start Keycloak and Kafka

From the repository root:

```powershell
docker compose up -d
```

Keycloak imports [`keycloak/ebank-realm.json`](keycloak/ebank-realm.json) on its first start: the realm, both roles, the public client `ebank-angular` and the demo users. Wait until <http://localhost:8080/realms/ebank-realm> answers (about 30 seconds).

To start again from a clean state: `docker compose down -v` then `docker compose up -d`.

### 2. Build the back end

```powershell
mvn clean package -DskipTests
```

> On this machine `.\mvnw.cmd` fails because of the apostrophe in the OneDrive folder name; use `mvn` from the PATH.

### 3. Configure the bot (only if you run it)

```powershell
$env:OPENAI_API_KEY="sk-..."
$env:DISCORD_TOKEN="..."
$env:TELEGRAM_TOKEN="..."
$env:TELEGRAM_USERNAME="your_bot_name"
```

Never commit real keys.

### 4. Start the services, one terminal each, in this order

```powershell
java -jar discovery-service/target/discovery-service-0.0.1-SNAPSHOT.jar
java -jar customer-service/target/customer-service-0.0.1-SNAPSHOT.jar
java -jar ebank-service/target/ebank-service-0.0.1-SNAPSHOT.jar
java -jar credit-service/target/credit-service-0.0.1-SNAPSHOT.jar
java -jar analytics-service/target/analytics-service-0.0.1-SNAPSHOT.jar
java -jar ebank-bot/target/ebank-bot-0.0.1-SNAPSHOT.jar
java -jar gateway-service/target/gateway-service-0.0.1-SNAPSHOT.jar
```

`ebank-bot` connects to the three MCP servers at start-up, so start it after `customer-service`, `ebank-service` and `credit-service`. Wait until every service is `UP` in Eureka before using the SPA; the gateway answers 404 while a route is not registered yet.

### 5. Start the Angular application

```powershell
cd angular-front
npm install
npm start
```

`npm install` is required once after pulling Suite V2, because it adds `keycloak-js`. Open <http://localhost:4200>: you are redirected to the Keycloak login page.

---

## Demo accounts

All passwords are `1234`.

| Username | Role | E-Bank customer | What he can do |
|---|---|---|---|
| `client1` | `CLIENT` | n° 1 (Marouane) | Deposit requests, read his own requests, link Telegram, receive notifications |
| `client2` | `CLIENT` | n° 2 (Rim) | Same, for his own data only |
| `conseiller1` | `CONSEILLER` | — | Read and process every request, both dashboards, accounts, chatbot page |

Keycloak administrator: `admin` / `admin`.

The link between a Keycloak user and an E-Bank customer is the user attribute `customerId`, copied into the token as the claim `customer_id`.

---

## Scenarios to test

The complete walk-through, with what to say and what to expect at each step, is in [docs/DEMO-CREDIT.md](docs/DEMO-CREDIT.md). In short:

1. **Two channels, one client.** Log in as `client1`, deposit a request in *Nouvelle demande*, then link Telegram (*Lier Telegram* → `/link CODE` in the bot) and deposit a second one with `/credit`. Both appear in *Mes demandes*.
2. **Advisor.** In another browser (or a private window) log in as `conseiller1`: both requests are in *Demandes de crédit*. Refuse the Telegram one with a motif; *Tableau de bord* and the status in the client space update by themselves.
3. **Rights.** A client has no advisor menu, and the API itself answers 403 (commands below).
4. **Interrupted Telegram deposit.** `/credit`, amount, duration, then `non` (or nothing): no request is created.
5. **Real-time analytics.** As `conseiller1`, open *Opérations temps réel* and record operations: the indicators change within a couple of seconds.
6. **Notifications extension.** When the advisor decides, `client1` sees a toast. *Rejouer l'événement* sends the same event again: still one notification.

Without a browser or a Telegram token, the script below plays scenarios 1 to 4 and 6 through the API (the Telegram channel is simulated by calling the MCP tools exactly as the bot does):

```powershell
python docs/demo/credit-demo.py
```

Proving the rights by hand in PowerShell:

```powershell
function Get-Token($user) {
  (Invoke-RestMethod http://localhost:8080/realms/ebank-realm/protocol/openid-connect/token -Method Post `
     -Body @{ grant_type='password'; client_id='ebank-angular'; username=$user; password='1234' }).access_token
}
$c1 = @{ Authorization = "Bearer $(Get-Token client1)" }
$c2 = @{ Authorization = "Bearer $(Get-Token client2)" }
$api = 'http://localhost:9999/CREDIT-SERVICE/api/credits'

Invoke-RestMethod "$api/mine" -Headers $c1                       # 200: own requests
Invoke-RestMethod "$api/mine/CRD-XXXX" -Headers $c2              # 403: request of another client
Invoke-RestMethod "$api/stats" -Headers $c1                      # 403: dashboard is for advisors
Invoke-RestMethod "$api/CRD-XXXX/decision" -Method Post -Headers $c1 `
  -ContentType application/json -Body '{"decision":"ACCEPTEE"}'  # 403: a client cannot decide
Invoke-RestMethod "$api/mine"                                    # 401: no token
```

---

## Security model

- **Login.** Angular uses `keycloak-js` (`src/app/services/auth.ts`): authorization code flow with PKCE, `login-required`. An HTTP interceptor adds `Authorization: Bearer <token>` to every gateway call and refreshes the token when needed.
- **Gateway.** Resource server: no request passes without a valid token. `/CUSTOMER-SERVICE/**` and `/EBANK-BOT/**` require `CONSEILLER`. Internal endpoints (`/*/mcp`, `/*/h2-console`, `/*/actuator`) are denied.
- **Microservices.** `credit-service`, `ebank-service` and `analytics-service` are resource servers too and validate the forwarded token themselves, so calling them directly on their port does not bypass the rules. The Keycloak claim `realm_access.roles` is mapped to Spring authorities `ROLE_CLIENT` / `ROLE_CONSEILLER`.
- **Rights, applied on the server.**

| Action | CLIENT | CONSEILLER |
|---|---|---|
| Deposit a request, read **own** requests, link Telegram, read own notifications | yes | 403 |
| Read a request of another client | 403 | — |
| List all requests, read one by reference, decide | 403 | yes |
| Credit dashboard (`/api/credits/stats`) | 403 | yes |
| Real-time dashboard (`/api/analytics/**`), accounts and operations | 403 | yes |

- **Identity.** The customer id is never accepted from the request: `CustomerIdentity` reads it from the token. The Angular route guards only hide menus; they are not the protection.
- **Telegram.** The MCP tool receives a chat id only. `credit-service` finds the customer through `telegram_identity_links`, which can only be filled with a one-time code (10 minutes, single use) generated in an authenticated Angular session. The credit tools are not given to the LLM: they are called by a deterministic flow after an explicit confirmation.

---

## API reference

All paths below are reached through the gateway as `http://localhost:9999/<SERVICE-NAME-IN-UPPERCASE>/...`.

### `credit-service`

| Method | Endpoint | Role | Description |
|---|---|---|---|
| `POST` | `/api/credits` | CLIENT | `{ "amount": 15000, "durationMonths": 24 }` → reference + `EN_ATTENTE` |
| `GET` | `/api/credits/mine` | CLIENT | Requests of the caller, both channels |
| `GET` | `/api/credits/mine/{reference}` | CLIENT | One own request; 403 if it belongs to someone else |
| `POST` | `/api/credits/telegram-link/code` | CLIENT | One-time code to send to the bot |
| `GET` | `/api/credits/telegram-link` | CLIENT | Whether a Telegram chat is linked |
| `GET` | `/api/notifications/mine` | CLIENT | Notifications of the caller |
| `POST` | `/api/notifications/{id}/read` | CLIENT | Mark as read |
| `GET` | `/api/credits` | CONSEILLER | All requests |
| `GET` | `/api/credits/{reference}` | CONSEILLER | One request |
| `POST` | `/api/credits/{reference}/decision` | CONSEILLER | `{ "decision": "ACCEPTEE" \| "REFUSEE", "motif": "..." }`; motif required to refuse (400); second decision refused (409) |
| `POST` | `/api/credits/{reference}/decision/replay` | CONSEILLER | Demo: publish the decision event again |
| `GET` | `/api/credits/stats?from=2026-12-01&to=2026-12-31` | CONSEILLER | Counts per status and average decision delay; both dates optional, filter on the deposit date |

MCP tools (endpoint `/mcp`, internal): `submitCreditRequest(telegramChatId, amount, durationMonths)` and `linkTelegramAccount(telegramChatId, code)`.

### `ebank-service`

| Method | Endpoint | Role | Description |
|---|---|---|---|
| `GET` | `/accounts`, `/accounts/{id}` | CONSEILLER | Accounts enriched with their customer |
| `POST` | `/accounts/{id}/operations` | CONSEILLER | `{ "type": "DEBIT" \| "CREDIT", "amount": 250 }`; updates the balance and publishes the event |
| `GET` | `/accounts/{id}/operations` | CONSEILLER | Operations of an account |

### `analytics-service`

| Method | Endpoint | Role | Description |
|---|---|---|---|
| `GET` | `/api/analytics/summary?minutes=30` | CONSEILLER | Totals, indicators per account, indicators per account and per time window |

### `customer-service` and `ebank-bot`

`GET /customers`, `GET /customers/{id}`, `POST /customers`; `GET /chat` and `GET /chatStream` (`query`, `conversationId`). Through the gateway both require `CONSEILLER`.

---

## Kafka topics and analytics

| Topic | Producer | Consumer | Content |
|---|---|---|---|
| `bank-operations` | `ebank-service`, after each saved operation | `analytics-service` (Kafka Streams) | `{ operationId, accountId, type, amount, timestamp }`, key = account id |
| `credit-decisions` | `credit-service`, after each decision | `credit-service` notification listener | `{ eventId, reference, customerId, status, motif, ... }` |

`analytics-service` builds one topology (`OperationsTopology`): the stream is grouped by account and aggregated twice, once since the beginning (store `account-totals`) and once per tumbling time window (store `account-windows`, 60 seconds by default, see `analytics.window-seconds`). Each aggregate holds the number of operations and the cumulated debits and credits. The REST API reads these state stores with interactive queries, and the Angular page *Opérations temps réel* polls it every two seconds.

Watching the topic from a terminal:

```powershell
docker exec -it ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic bank-operations --from-beginning
```

---

## Notifications extension

Chosen extension: **Notifications**. When an advisor decides, `credit-service` publishes a `credit-decisions` event whose `eventId` is `DECISION-<reference>`. A Kafka listener stores one `Notification` per `eventId` (unique column): if the same event arrives again, no second row is created and only a delivery counter is incremented. The SPA polls `/api/notifications/mine`, shows a toast for each unread notification and remembers the event ids already displayed.

To demonstrate the duplicate case, the advisor page has a *Rejouer l'événement* button (`POST .../decision/replay`). The client still has a single notification, and *Mes demandes* shows "événement reçu 2 fois, une seule notification affichée".

If Kafka is down when a decision is taken, the notification is stored directly so the client is still informed.

---

## How the AI chatbot works

1. `EbankAiAgent` builds a `ChatClient` with a French system prompt: answer as a banking assistant, always call the available tools, otherwise answer `JE NE SAIS PAS`.
2. `customer-service`, `ebank-service` and `credit-service` expose tools with `@McpTool` over the streamable MCP protocol on `/mcp`; `ebank-bot` is the MCP client.
3. `MessageChatMemoryAdvisor` keeps one conversation per `conversationId`.
4. On Telegram, `CreditRequestFlow` intercepts `/start`, `/link` and `/credit` before the LLM. The credit conversation is a small state machine (amount → duration → recap → confirmation); nothing is sent to `credit-service` before `oui`, and a conversation left unfinished expires after 10 minutes.

---

## Testing

```powershell
mvn -pl credit-service -Dtest=CreditServiceTest test       # business rules of credit requests
mvn -pl ebank-bot -Dtest=CreditRequestFlowTest test        # no MCP call before confirmation
mvn -pl analytics-service -Dtest=AccountStatsTest test     # aggregation logic
cd angular-front; npm test
```

The generated `contextLoads()` tests start the whole Spring context; the one in `ebank-bot` needs the three MCP servers to be running.

---

## Project structure

```text
EBank-Microservices-App/
├── docker-compose.yml              # Keycloak + Kafka
├── keycloak/ebank-realm.json       # realm, roles, client, demo users (imported at start-up)
├── discovery-service/              # Eureka, 8761
├── customer-service/               # customers + MCP, 8056
├── ebank-service/                  # accounts, operations, Kafka producer, 8057
├── credit-service/                 # credit requests, Telegram link, notifications, MCP, 8059
│   └── src/main/java/ecommsapp/creditservice/
│       ├── security/               # SecurityConfig, CustomerIdentity (identity from the token)
│       ├── events/                 # decision events: publisher, listener, topic
│       ├── service/                # CreditService, NotificationService
│       └── controllers/            # REST API with @PreAuthorize
├── analytics-service/              # Kafka Streams topology + dashboard API, 8060
├── ebank-bot/                      # AI agent, Telegram /link and /credit flow, Discord, 8058
├── gateway-service/                # Spring Cloud Gateway + token validation, 9999
├── angular-front/src/app/
│   ├── services/                   # auth (Keycloak), credit-api, notifications
│   ├── interceptors/, guards/      # bearer token, role guards
│   ├── credit-new/, my-credits/, telegram-link/        # client space
│   ├── advisor-credits/, advisor-dashboard/            # advisor space
│   └── analytics-dashboard/                            # real-time operations
└── docs/                           # demo guide, demo script, screenshots
```

---

## Limitations

- Data is in memory (H2): restarting a service resets its data. Restart `credit-service` before a demo to start from zero.
- The dashboards and notifications are refreshed by polling every few seconds, not pushed by the server.
- The MCP endpoints are protected by network position only: they are denied at the gateway and meant to be reachable from `ebank-bot` alone. A production setup would give the bot its own service account (client credentials).
- `customer-service` and `ebank-bot` are protected at the gateway but have no security of their own on their direct ports.
- The Telegram and Discord assistant answers questions about customers and accounts to anyone who talks to the bot; only the credit commands are tied to a verified identity.
- The Keycloak client allows the password grant so that the demo script and the PowerShell commands can obtain tokens; disable *Direct access grants* outside a demo.

---

## Screenshots

Screens of the first part of the project, stored in [`docs/screenshots`](docs/screenshots).

![Accounts page](docs/screenshots/accounts.png)

![Chatbot page](docs/screenshots/chatbot.png)

![Eureka dashboard](docs/screenshots/eureka-dashboard.png)

![Customer API documentation](docs/screenshots/customer-swagger.png)

![Account API documentation](docs/screenshots/ebank-swagger.png)

### Credit requests

Sign-in through Keycloak (OpenID Connect).

![Keycloak login](docs/screenshots/credit-01-login.png)

Client space after login.

![Client home page](docs/screenshots/credit-02-client-home.png)

The client enters the amount and the duration.

![New credit request form](docs/screenshots/credit-03-new-request.png)

Summary to confirm before the request is sent.

![Request summary](docs/screenshots/credit-04-confirmation.png)

The request is saved with its reference and the status *En attente*.

![Request saved](docs/screenshots/credit-05-submitted.png)

One-time code that links a Telegram chat to the client.

![Telegram linking code](docs/screenshots/credit-06-telegram-link.png)

Once the client has sent the code to the bot, the page confirms that the chat is linked.

![Telegram account linked](docs/screenshots/telegram-01-linked.png)

The client then submits a request in Telegram with `/credit`: amount, duration, summary, and confirmation with `oui`.

![Credit request in Telegram](docs/screenshots/telegram-02-credit-request.png)

The advisor sees the requests of every client.

![Advisor request list](docs/screenshots/credit-07-advisor-requests.png)

A reason is mandatory to refuse a request.

![Refusing a request](docs/screenshots/credit-08-advisor-decision.png)

The client sees both decisions and is notified.

![Client notifications](docs/screenshots/credit-09-client-notifications.png)

Pending, accepted and refused requests, with the average decision time.

![Advisor dashboard](docs/screenshots/credit-10-advisor-dashboard.png)

Bank operations aggregated with Kafka Streams.

![Real-time operations](docs/screenshots/credit-11-realtime-analytics.png)

REST API of `credit-service`.

![Credit API documentation](docs/screenshots/credit-12-swagger.png)
