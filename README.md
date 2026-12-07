# Z Bank – Credit Card Application (HCL Hackathon)

Backend: Java 17 · Spring Boot 3.2 · Spring Cloud Gateway/Eureka · Kafka · MySQL 8 · event-driven services
Frontend: React 18 · TypeScript · Vite (`frontend/`)

External API entry: Gateway :8080 · Eureka registry :8761 · Grafana/Loki logs :3000/:3100.

```
Browser ─► React UI :5173 ─► API Gateway :8080 ─► Eureka :8761
                                     ├─ /api/auth, /api/applications, /api/assistant, /api/support ─► application-service :8081
                                     ├─ /api/cards ───────────────────► card-service :8083
                                     └─ /api/ratings ─────────────────► credit-rating-service :8082
application-service ── Kafka choreography saga ──► credit-rating-service ──► card-service
Grafana Alloy tails service logs ─► Loki :3100 ─► Grafana :3000
```

## Distributed-system patterns
- API Gateway on port 8080 routes /api traffic by Eureka service ID and applies Resilience4j circuit breakers with JSON 503 fallbacks.
- Eureka on port 8761 is the local service registry; application, rating, card, and gateway instances register on startup.
- Application processing uses Kafka choreography: application submitted, credit score calculated, then card decision. The application row stores sagaState (SUBMITTED, CREDIT_CHECKED, or a terminal decision); late Kafka events cannot overwrite a terminal result.
- Gateway adds X-Correlation-ID. Servlet services log method/path/status/duration with the same ID, without logging request bodies. Grafana Alloy tails logs/*.log and ships them to Loki; Grafana is preconfigured with Loki.
- Grafana is available at http://localhost:3000 (local default admin/admin; override with GRAFANA_USER and GRAFANA_PASSWORD). LOG_FIRST_PIN defaults to false because centralized logs collect local service logs.
- Admin can create applications for customer1 or customer2 from the Apply page; normal customers can only submit for their own account.

## Why React + Vite + TypeScript
- **React**: the most widely known UI library, so any reviewer can read it; hooks + context were enough, no state library needed.
- **Vite**: starts in about a second, and its dev-server **proxy** forwards `/api/*` to the right microservice. The browser only ever talks to `localhost:5173`, so no CORS setup is needed on three backends.
- **TypeScript**: the API shapes (`src/api/types.ts`) mirror the Java records, so a field mismatch fails at compile time.
- **No UI kit**: four forms and one status page do not justify a component library; plain CSS keeps the dependency list to react, react-dom and react-router.
- Tests with Vitest + Testing Library run without a browser or backend.

## Run everything
Prereqs: **JDK 17, Maven 3.9+, Node 18+, Docker**.

### Option A – one command
```bash
./scripts/run-all.sh      # MySQL + Kafka + Loki + Grafana (docker), Eureka, gateway, services and UI. Logs in ./logs
./scripts/stop-all.sh     # stop everything
```
Open http://localhost:5173. Gateway: http://localhost:8080; Eureka: http://localhost:8761; Grafana: http://localhost:3000.

### Run the complete application in Docker Compose

The default Compose command starts MySQL, Kafka, and observability. To also build and run all backend services and the production frontend container:

```bash
docker compose --profile app up -d --build
```

This publishes the app at http://localhost:5173, gateway at http://localhost:8080, Eureka at http://localhost:8761, and Grafana at http://localhost:3000. The full-stack profile connects its services to the Compose MySQL and Kafka containers. The MySQL host port can be changed with `MYSQL_HOST_PORT` if port 3306 is already occupied.

### Option B – step by step (separate terminals)
```bash
docker compose up -d                              # MySQL + Kafka + Loki + Grafana
mvn clean install                                 # 2. build + backend tests
mvn -pl service-registry spring-boot:run         # :8761
mvn -pl application-service spring-boot:run       # :8081
mvn -pl credit-rating-service spring-boot:run     # 4. :8082
# Optional, local demo only: LOG_FIRST_PIN=true prints sensitive demo card/PIN values to logs.
LOG_FIRST_PIN=true mvn -pl card-service spring-boot:run   # :8083
mvn -pl api-gateway spring-boot:run               # :8080
cd frontend && npm install && npm run dev         # 6. UI on :5173
```
Windows PowerShell: set the variable with `$env:LOG_FIRST_PIN="true"` before the card-service command.
Secrets come from environment variables (see `.env.example`); the built-in defaults are for local dev only.
All three services must share the same `JWT_SECRET`; application-service and card-service must share `DOCUMENT_HASH_KEY`.

### Use local MySQL instead of the Docker MySQL container

If MySQL is already running on `localhost:3306`, start the launcher with `USE_LOCAL_MYSQL=true` so it starts Kafka and observability without trying to bind Docker MySQL to the same port:

```bash
USE_LOCAL_MYSQL=true ./scripts/run-all.sh
```

The services use their configured database credentials in each `application.yml`. Ensure those credentials work with the local MySQL instance and have access to the configured databases. Do not set `DB_USERNAME` or `DB_PASSWORD` on this command unless you want those environment variables to override the per-service configuration.

## Credit card controls

A card is activated when the customer changes its first-time PIN. After activation, customers can:

- View current balance, available credit, and posted transaction history.
- Enable or disable domestic and international POS, tap-and-pay, online, and ATM transactions independently.
- Set a maximum amount per transaction for each region/channel pair. Tap-and-pay limits apply to each individual tap.
- Use the demo authorization endpoint to see controls and available credit enforced, then download a PDF or XLSX statement.

International transactions default to disabled; domestic channels default to enabled. All initial per-transaction limits equal the card credit limit. Demo transactions and payments are persisted to the local ledger; this does not connect to a real payment processor or move money between bank accounts.

Customers can also:

- Make a demo payment against the outstanding balance; payments cannot exceed the current balance and appear in downloadable statements.
- Report a posted transaction as fraud. A transaction can only be reported once, and the report is visible to admins for review.
- Report a card as lost or stolen. The card is blocked immediately. Customers can request a replacement, which an admin can issue; the replacement must be activated by setting a new PIN.
- Request a higher credit limit and submit their updated annual salary. The limit changes only after admin approval.

Admins can open **Card service** in the UI to review limit increases, issue replacement cards, and record fraud investigation outcomes. Replacement first-time PINs follow the existing local demo PIN logging setting (`LOG_FIRST_PIN`); configure a real PIN delivery channel before using this flow outside the demo.

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/cards/{applicationId}/balance` | Current balance and available credit |
| GET | `/api/cards/{applicationId}/controls` | Read all eight regional/channel controls |
| PUT | `/api/cards/{applicationId}/controls` | Replace all eight controls |
| POST | `/api/cards/{applicationId}/transactions` | Demo authorization and ledger posting |
| GET | `/api/cards/{applicationId}/transactions` | Posted transactions for the statement |
| POST | `/api/cards/{applicationId}/payments` | Record a demo payment `{ "amount": 50.00 }` |
| GET | `/api/cards/{applicationId}/payments` | Payment history |
| POST | `/api/cards/{applicationId}/transactions/{transactionId}/fraud-report` | Report a transaction `{ "reason": "I did not make this purchase" }` |
| POST | `/api/cards/{applicationId}/lost-card` | Block immediately and optionally request replacement `{ "replacementRequested": true, "message": "Lost while travelling" }` |
| POST | `/api/cards/{applicationId}/credit-limit-increase` | Request review `{ "requestedLimit": 30000, "annualSalary": 120000, "message": "Salary increased" }` |
| GET | `/api/cards/service-requests` | Customer's servicing requests; admins can see all |
| GET | `/api/cards/fraud-reports` | Customer's fraud reports; admins can see all |
| POST | `/api/cards/admin/service-requests/{requestId}/decision` | Admin review `{ "decision": "APPROVE", "message": "Approved" }` |
| POST | `/api/cards/admin/fraud-reports/{reportId}/resolve` | Admin outcome `{ "resolution": "Transaction reversed after review" }` |
| GET | `/api/cards/{applicationId}/statement.pdf` | Download PDF statement |
| GET | `/api/cards/{applicationId}/statement.xlsx` | Download Excel statement |

Example controls payload:

```json
{
  "controls": [
    {"region":"DOMESTIC","channel":"POS","enabled":true,"perTransactionLimit":500.00},
    {"region":"DOMESTIC","channel":"TAP","enabled":true,"perTransactionLimit":100.00},
    {"region":"DOMESTIC","channel":"ONLINE","enabled":true,"perTransactionLimit":1000.00},
    {"region":"DOMESTIC","channel":"ATM","enabled":false,"perTransactionLimit":200.00},
    {"region":"INTERNATIONAL","channel":"POS","enabled":false,"perTransactionLimit":500.00},
    {"region":"INTERNATIONAL","channel":"TAP","enabled":false,"perTransactionLimit":100.00},
    {"region":"INTERNATIONAL","channel":"ONLINE","enabled":false,"perTransactionLimit":1000.00},
    {"region":"INTERNATIONAL","channel":"ATM","enabled":false,"perTransactionLimit":200.00}
  ]
}
```

Demo transaction example: `POST /api/cards/{applicationId}/transactions` with `{ "region":"DOMESTIC", "channel":"TAP", "amount":25.00, "merchantName":"Coffee Shop" }`. Each endpoint requires the card owner’s bearer token.

## Jenkins CI/CD

The root `Jenkinsfile` runs the complete backend test suite with `mvn clean verify`, installs the frontend from its lockfile, runs all Vitest cases, and builds the production frontend. It then builds Docker images for the backend services and frontend. A multibranch pipeline deploys the `main` branch to the Jenkins agent's Docker Compose staging stack and checks the gateway and UI health endpoints. Pull request and feature branches run build and tests without deploying.

Configure a Jenkins multibranch pipeline for this repository with a JDK 17, Maven 3.9+, Node.js 20+, Docker Engine, and Docker Compose v2 available on its agent. Jenkins must have the JUnit, Pipeline, GitHub Branch Source, and Credentials Binding plugins. The deploy stack publishes the API gateway on host port `8081` (the normal local Compose default remains `8080`) to avoid colliding with Jenkins, and publishes the UI on `5173`. Keep ports `8081`, `5173`, `13306`, `8761`, `9092`, `3000`, and `3100` available on the deployment Docker host. Add these Secret Text credentials before enabling the `main` deployment stage:

| Credential ID | Value |
|---|---|
| `zbank-jwt-secret` | At least 32 characters; same value for every service |
| `zbank-document-hash-key` | Shared HMAC key for application and card services |
| `zbank-data-encryption-key` | Base64 encoded 32-byte AES key |
| `zbank-db-password` | Password for the Compose `zbank` database user |
| `zbank-mysql-root-password` | Compose MySQL root password |
| `zbank-openai-api-key` | OpenAI API key used by the authenticated assistant |

The deployment stack keeps database and observability data in named Docker volumes. The Jenkins agent's Docker host is the deployment target; this pipeline does not publish images to an external registry or deploy to cloud infrastructure.

## AI assistant

The signed-in UI includes an OpenAI-powered assistant at **AI assistant**. It answers general ZBank questions and can open the secure application flow, collect and submit a fraud report through the existing card API, or save a support callback request. Customers submit the callback from the chat; admins can review requests on **Card service**. Callback phone numbers and topics are stored in the application database, and the list endpoint is admin-only.

For local Compose, add `OPENAI_API_KEY` to an untracked root `.env` file (start from `.env.example`) or export it in the shell before Compose starts. Set the Jenkins Secret Text credential `zbank-openai-api-key` for staging. The key is read only by `application-service`; it is never sent to the browser or committed. The default model is `gpt-4o-mini` and can be changed with `OPENAI_MODEL`. The assistant endpoint is `POST /api/assistant/chat`; it accepts the latest 12 `user`/`assistant` turns and returns a reply plus a suggested next action. Messages are forwarded to OpenAI for responses; the request uses `store: false`, and ZBank does not save chat transcripts.

```http
POST /api/assistant/chat
Authorization: Bearer <access-token>
Content-Type: application/json

{"messages":[{"role":"user","content":"I want to report a suspicious transaction"}]}
```

The UI asks for confirmation details before submitting a fraud report or callback request. Callback example: `POST /api/support/callbacks` with `{ "phone": "+1 555 010 1234", "preferredTime": "Weekdays 9 AM–noon", "topic": "I need help with a payment" }`. `GET /api/support/callbacks` is admin-only; the support request is associated with the authenticated username.

## Test end to end

### 1. In the browser (about 5 minutes)
Sign in as `customer1` / `customer1-pass`.

| # | Do this | Expect |
|---|---|---|
| 1 | Apply: salary **250000**, cards empty, document `P1234567` | Status page moves *Processing → Approved*, **PLATINUM, $40,000**, score 500 |
| 2 | Apply: salary **100000**, new document number | **VISA, $10,000**, score 150 |
| 3 | Apply: salary **30000**, new document number | *Additional documents required*, score 50, no card |
| 4 | Apply: salary 250000, **cards held = 2**, new document number | **GOLD, $20,000**, score 300 |
| 5 | Apply: salary 30000, **existing credit score = 500**, new document number | PLATINUM (provided score used as is) |
| 6 | Re-submit document `P1234567` | Red banner: active application already exists (409) |
| 7 | Submit with a date of birth under 18 / bad phone / bad email | Inline errors, no request sent |
| 8 | `grep DEMO logs/card-service.log` (or the card-service console) | Line with `cardNumber=…` and `firstTimePin=…` for application 1 |
| 9 | **Change PIN**: card number, first-time PIN, document `P1234567`, new PIN `7391` ×2 | Green "PIN updated", audit `PIN GENERATED` |
| 10 | Repeat step 9 | Error: PIN already changed (409) |
| 11 | New card, wrong first-time PIN 3 times | 3rd failure blocks the card; a correct PIN then returns "Card is blocked" (423) |
| 12 | Open application 1 again | PIN shows "Changed – card is ready to use" |
| 13 | Sign out, sign in as `customer2`, paste application 1's ID in *Find an application* | "Application not found" (ownership enforced) |
| 14 | Sign in as `admin`, paste the same ID | Visible. Admin can create and manage applications |
| 15 | Enter a wrong password 11 times within a minute | "Too many requests" (429) |

### 2. API smoke test (no browser)
```bash
./scripts/e2e.sh        # logs in, applies for 5 scenarios, checks scores/cards/ownership/401/400/409/422
```

### 3. Automated tests
```bash
mvn test                              # backend: unit + web-layer tests, no DB/Kafka needed
cd frontend && npm test               # UI: validation, API client, login/apply/status/PIN flows
```

### Troubleshooting
- *Status stays "Processing"*: credit-rating-service or card-service is not running, or Kafka is not up. Check `logs/*.log`.
- *"Cannot reach the server"* in the UI: application-service (8081) or card-service (8083) is down.
- *Everything returns 401*: services were started with different `JWT_SECRET` values.
- *PIN change says "Invalid card details"*: the document ID must equal the document number from the application, and the card must belong to the signed-in user.

## Security
| Concern | What is done |
|---|---|
| Authentication | JWT (HS256, issuer `https://zbank.local`, 30 min). application-service issues tokens at `POST /api/auth/token`; all three services validate them as OAuth2 resource servers. |
| Authorization | `CUSTOMER` can apply, read **own** application/card, change **own** PIN. `ADMIN` can read any application/card and `/api/ratings/{id}`. Others get 404/403. |
| Secrets | DB creds, JWT secret, encryption key, hash key, demo passwords all via env vars. JWT secret < 32 bytes is refused at startup. |
| Data at rest | Document number stored AES-256-GCM encrypted; lookups use an HMAC column. PINs are BCrypt hashes. |
| Data in Kafka | Events carry the document HMAC, not the raw number. |
| PIN logging | Off by default; enabled only with `LOG_FIRST_PIN=true (local demo only; prints sensitive demo card/PIN values to logs)`. |
| Brute force | 10 token requests/min/IP, 5 PIN changes/min/IP, card blocked after 3 wrong first-time PINs. |

Demo users (change passwords via env): `customer1`, `customer2`, `admin` (defaults `<name>-pass`).
Not covered: TLS, Kafka auth/ACLs, a real identity provider, a distributed rate limiter, secret manager.

## Test inventory
| Module | Test class | Covers |
|---|---|---|
| application-service | `ApplyRequestValidationTest` | every field-level validation rule |
| | `ApplicationServiceTest` | age rule, duplicate rule, encrypted document, hash-only event, ownership |
| | `ApplicationEventHandlingTest` | score/decision events update the application, unknown ids ignored |
| | `ApplicationApiTest` | 401/403/202/400/404/409 mapping, token endpoint, deny-by-default |
| | `SecurityTest` | JWT issue/verify, forged token, bad password, short secret, AES round trip |
| | `TokenRateLimitTest` | 429 on login flood |
| credit-rating-service | `CreditScoreRulesTest` | every scoring rule and boundary |
| | `RatingServiceTest` | provided vs calculated, idempotent redelivery |
| | `RatingApiTest` | admin-only access |
| card-service | `CardRulesTest` | tier/limit allocation, Luhn numbers, masking, weak PINs |
| | `CardServiceTest` / `CardServiceEdgeCaseTest` | issuing, additional docs, PIN change rules, lockout, ownership, duplicates |
| | `CardApiTest` / `PinRateLimitTest` | PIN API validation, roles, masked output, 429 |
| frontend | `validation.test.ts`, `client.test.ts`, `App.test.tsx` | 35 tests: form rules, API client (token, errors, 401 handling), routing/roles, login, apply, status, PIN flows |

## Assumptions
- Salary exactly 200000 or 50000 falls in the 150 band (spec leaves boundaries open).
- 2+ existing cards (score 300) is checked before the salary rules.
- A provided score is returned as is; it maps to the highest tier whose minimum it meets (>=500 / >=300 / >=150), otherwise additional documents.
- Age >= 18 and one active application per identity document.
- First-time PIN is only logged (delivery is out of scope); PINs stored BCrypt-hashed; card blocked after 3 wrong attempts.
