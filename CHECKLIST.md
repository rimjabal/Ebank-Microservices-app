# E-Bank Suite V2 — Checklist

Based on `Projet E-Bank - Suite V2.pdf` and the target architecture diagram. Updated on 2026-12-19 after the second work session.

Legend: `[x]` written · `[~]` partly · `[ ]` still to do

**Read this first.** Everything marked `[x]` below is written, but the Java code of this session could not be compiled or run where it was written (no JDK 21, Maven, Docker or network there). The Angular code was type-checked with the Angular compiler, with a stand-in for the `keycloak-js` typings. The first thing to do is section 9.

## 0. Existing base

- [x] Discovery Service, API Gateway, Customer Service, Ebank Service, Chatbot IA, Angular accounts and chatbot pages
- [x] Config Service: left out on purpose (not required by the brief); removed from the README diagram

## 1. Credit request microservice

- [x] Own Spring Boot module and database (`credit-service`, H2 `credits-db`), reachable through the gateway
- [x] Reference + status `EN_ATTENTE` on creation
- [x] Accept / refuse by the advisor, motif required to refuse (400), decision kept (409 on a second one)
- [x] Same validation for both channels
- [x] Requests attached to the **verified** identity: the customer id comes from the Keycloak token (`CustomerIdentity`), no longer from the request
- [x] Advisor username stored with the decision

## 2. Deposit from Angular

- [x] Form with amount and duration, recap, confirmation, reference shown (`credit-new`)
- [x] "Mes demandes" page with both channels and automatic refresh (`my-credits`)
- [x] Routes, navbar per role, home page

## 3. Deposit from Telegram via MCP

- [x] MCP tool `submitCreditRequest`, recap, explicit confirmation, reference returned
- [x] Interrupted exchange creates nothing
- [x] Telegram linked from an authenticated Angular session: one-time code (`telegram-link` page) + `/link CODE` in the bot + MCP tool `linkTelegramAccount`
- [x] Credit tools removed from the LLM's tool list (only the deterministic flow can call them)

## 4. Real-time analytics with Kafka

- [x] Kafka in `docker-compose.yml`
- [x] Operations in `ebank-service` (`POST /accounts/{id}/operations`), balance updated
- [x] Event published to the topic `bank-operations` after each operation
- [x] `analytics-service` with a Kafka Streams topology: count, cumulated debits and credits, per account and per time window
- [x] REST API over the state stores, routed through the gateway
- [x] Angular dashboard refreshed automatically, with a form to record operations

## 5. Security with Keycloak

- [x] Keycloak in `docker-compose.yml`, realm imported from `keycloak/ebank-realm.json` (roles, client, demo users)
- [x] Angular login with `keycloak-js` (OpenID Connect, PKCE), bearer-token interceptor, role guards
- [x] Gateway, `credit-service`, `ebank-service` and `analytics-service` as OAuth 2.0 resource servers
- [x] Client: deposits and reads only his own requests (403 on another client's request)
- [x] Advisor only: list, decide, both dashboards
- [x] MCP, H2 console and actuator endpoints denied at the gateway
- [~] Bot → `credit-service` MCP call: trusted by network position, not by a token (documented as a limitation)

## 6. Advisor dashboard in Angular

- [x] Pending / accepted / refused counts and average delay between deposit and decision
- [x] Filter on the deposit period (either bound optional)
- [x] Advisor list with accept / refuse and motif

## 7. Extension: Notifications

- [x] Decision event on Kafka (`credit-decisions`), client informed by a toast and a list
- [x] Same event received several times → one notification (unique `eventId`, delivery counter)
- [x] "Rejouer l'événement" button to demonstrate the duplicate case

## 8. Deliverables

- [x] Repository with code and launch configuration (`docker-compose.yml`, realm file)
- [x] README: launch steps, demo accounts, scenarios to test
- [x] Architecture diagram in the README (two deposit paths, Keycloak, MCP)
- [x] Demo guide `docs/DEMO-CREDIT.md` and script `docs/demo/credit-demo.py`
- [ ] Optional: put your own diagram image in `docs/` and link it from the README
- [ ] Optional: new screenshots of the Suite V2 pages
- [ ] Commit the work (nothing was committed; `credit-service` was not yet tracked by git either)

## 9. To do on your machine, in this order

- [ ] `docker compose up -d`, then check that <http://localhost:8080/realms/ebank-realm> answers and that you can log in to the admin console
- [ ] `mvn clean package -DskipTests` — first real compilation of the new Java code; fix or report any error
- [ ] `mvn -pl credit-service -Dtest=CreditServiceTest test`, `mvn -pl ebank-bot -Dtest=CreditRequestFlowTest test`, `mvn -pl analytics-service -Dtest=AccountStatsTest test`
- [ ] Start the services in the README order and check they are all `UP` in Eureka
- [ ] `cd angular-front`, `npm install` (adds `keycloak-js`), `npm start`, log in as `client1`
- [ ] `python docs/demo/credit-demo.py` — every line should print `OK`
- [ ] Rehearse the full scenario of `docs/DEMO-CREDIT.md`, including the real Telegram bot

Points most likely to need attention during that first run:

- Starter names for Spring Boot 4 (`spring-boot-starter-security-oauth2-resource-server`, `spring-boot-starter-kafka`) if Maven cannot resolve them.
- The `customer_id` claim: if a client gets "Aucun client E-Bank n'est associé à ce compte", check the user attribute `customerId` in Keycloak. A fallback for `client1` / `client2` is in `credit-service/src/main/resources/application.yml`.
- CORS on the gateway now that it also runs Spring Security (preflight `OPTIONS` requests are permitted without a token).
- Kafka Streams state on Windows: the stores are in memory to avoid RocksDB file-locking problems.
