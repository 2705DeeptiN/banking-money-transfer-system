# Harbor · Banking Money Transfer System

[Open the live application](https://harbor-banking-2705deeptin.vercel.app) · [API health](https://api-production-92b3d4e7.up.railway.app/actuator/health) · [CI runs](https://github.com/2705DeeptiN/banking-money-transfer-system/actions)

Harbor is a full-stack simulator for opening INR accounts, moving funds and reconciling balances against transaction history. **All funds are simulated.** Use fictional details and a unique test password. No bank or payment provider is connected.

![Desktop dashboard showing two accounts, their combined INR balance and recent activity](docs/screenshots/dashboard.png)

[Walkthrough](#try-a-transfer) · [Architecture](#architecture) · [Local setup](#run-locally) · [REST API](#rest-api) · [Tests](#verification) · [Deployment](#deployment)

## Try a transfer

1. Register in a regular browser window. Create a **Savings** account with ₹1,000.00.
2. In a private window, register a second user with another email. Open an account with ₹100.00 and copy its 12-digit account number.
3. In the first window, select **Transfer money**, enter the second account number and ₹125.25, review the details and confirm once.
4. Open **History** in each window. Compare the receipt reference and the balances below. Try sending another ₹900.00 from Savings. It should fail without adding a transaction or changing either balance.

| Account | Opening | Activity | Expected balance |
| --- | ---: | ---: | ---: |
| Sender | ₹1,000.00 | −₹125.25 | ₹874.75 |
| Recipient | ₹100.00 | +₹125.25 | ₹225.25 |
| **Total** | **₹1,100.00** | **₹0.00** | **₹1,100.00** |

For a single-user walkthrough, open two accounts under one profile. A transfer between them appears once as **Internal** in combined history and as a debit or credit in each account's history.

## Features and screenshots

- Register, sign in, view your profile through the API and sign out. Protected routes handle session expiry.
- Open multiple accounts with zero or positive balances. Copy account numbers and view individual and total balances.
- Review a transfer before sending it. Retrieve its receipt from either participating account.
- Filter activity by account, page through results and inspect opening credits, incoming transfers and outgoing payments.

| Enter a transfer | Insufficient funds | Account history |
| --- | --- | --- |
| ![Mobile transfer form with source balance](docs/screenshots/mobile-transfer.png) | ![Transfer rejected for exceeding the available balance](docs/screenshots/insufficient.png) | ![Mobile history filtered to one account](docs/screenshots/mobile-history.png) |

Screenshots come from a local Chrome test with synthetic data.

## Architecture

The backend is a modular monolith. Controllers validate DTOs, services enforce ownership and transaction boundaries, and repositories perform persistence. Spring Security authenticates requests before the controllers run. Exception handlers return structured errors.

```mermaid
flowchart TD
    UI["React pages and router"] --> Client["Session context and API client"]
    Client -->|JSON over HTTPS| Security["Spring Security · CORS · JWT · throttling"]
    Security --> Controllers["REST controllers and DTOs"]
    Controllers --> Services["Authentication · Accounts · Transfers · History"]
    Services --> JPA["Spring Data JPA and Hibernate"]
    Services --> SQL["JDBC ledger and history queries"]
    JPA --> DB[("MySQL 8.4 · InnoDB")]
    SQL --> DB
    Flyway["Flyway migrations"] --> DB
```

| Layer | Technology |
| --- | --- |
| Web | React 19, JavaScript, Vite 8, React Router 7, Tailwind CSS 4, Lucide React |
| API | Java 21, Spring Boot 4.1.3, Maven Wrapper, Spring MVC, Jakarta Validation, Springdoc OpenAPI, Actuator |
| Security | Spring Security, BCrypt, signed HS256 JWTs |
| Persistence | MySQL 8.4 LTS, Spring Data JPA, Hibernate, Spring JDBC, Flyway |
| Verification and delivery | JUnit, Mockito, MockMvc, Testcontainers, Node test runner, Playwright, Docker Compose, GitHub Actions, Vercel, Railway |

### Database schema

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    USERS ||--o{ TRANSACTIONS : initiates
    ACCOUNTS o|--o{ TRANSACTIONS : sends
    ACCOUNTS ||--o{ TRANSACTIONS : receives
    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        datetime created_at
        datetime updated_at
    }
    ACCOUNTS {
        bigint id PK
        bigint user_id FK
        char account_number UK
        varchar account_name
        decimal balance
        char currency
        datetime created_at
        datetime updated_at
    }
    TRANSACTIONS {
        bigint id PK
        char reference_number UK
        bigint source_account_id FK
        bigint destination_account_id FK
        bigint initiated_by FK
        varchar transaction_type
        decimal amount
        varchar description
        char idempotency_key
        datetime created_at
    }
```

[Flyway V1–V4](backend/src/main/resources/db/migration) create the tables and history indexes. MySQL enforces non-negative balances, positive transaction amounts, distinct transfer accounts and a unique request key per initiator. Amounts and balances use `DECIMAL(19,2)`. Account numbers are 12-character digit strings, including leading zeros.

Positive opening funding creates one `OPENING_BALANCE` row in the account creation transaction. Its source and key are null. A functional unique index limits each account to one opening row. Zero funding creates no entry. Each successful transfer creates one shared row. History queries use indexes on each account side, creation time and ID.

### How a transfer commits

1. [TransferService](backend/src/main/java/com/banking/transfer/service/TransferService.java) starts a new transaction at `READ_COMMITTED`. It looks up a previous result by authenticated user and UUID key, checks source ownership and resolves the recipient ID.
2. It locks both accounts for writing in ascending ID order. This consistent order reduces deadlocks. It rechecks ownership and the request key after waiting, then evaluates current balances using `BigDecimal`.
3. Insufficient funds or an overflowing destination balance abort the operation. A successful debit, credit and ledger insertion commit together. A failure rolls them back together.
4. The unique constraint on `(initiated_by, idempotency_key)` also covers simultaneous requests involving disjoint account pairs. After a duplicate-key rollback, a fresh transaction reads the committed result. Matching details return the original receipt. Changed details return HTTP 409.

If the response is lost, use **Retry transfer** to preserve the key and payload. Check History before starting a new transfer, especially after a reload. Lock failures can return HTTP 503. Retry the same request and key.

## Repository layout

```text
.github/workflows/ci.yml        Backend and frontend checks
backend/
  src/main/java/com/banking/
    auth/ user/ security/      Identity and access control
    account/ transfer/         Account and payment operations
    transaction/               Ledger, history and receipts
    common/ config/ exception/ Shared infrastructure
  src/main/resources/          Profiles and Flyway migrations
  src/test/                    JUnit and MySQL tests
  Dockerfile  railway.json     Production build and health settings
frontend/
  src/                         api, components, context, pages, routes, utils
  tests/  e2e/                 Node and browser tests
  vercel.json                  SPA routing and response headers
deploy/mysql/                  Memory-tuned database image
docs/                          Project plan and screenshots
compose.yaml  .env.example     Local database and configuration template
```

## Run locally

Install Git, JDK 21, Docker with Compose v2, and Node.js 24 with npm. Set `JAVA_HOME` to the JDK and start Docker. Maven is supplied by the wrapper. The browser tests also require Chrome or Edge.

### 1. Initialize the database

From a terminal with PowerShell 7, clone the repository and generate the three local secrets. This preserves an existing `.env`. If one already exists, check its values against [.env.example](.env.example).

```powershell
git clone https://github.com/2705DeeptiN/banking-money-transfer-system.git
Set-Location banking-money-transfer-system
if (-not (Test-Path .env)) {
    Get-Content .env.example | ForEach-Object {
        if ($_ -match '^(MYSQL_PASSWORD|MYSQL_ROOT_PASSWORD|JWT_SECRET)=$') {
            $_ + [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
        } else {
            $_
        }
    } | Set-Content .env -Encoding utf8
}
docker compose up -d --wait
docker compose ps
```

On other shells, copy the template to `.env` and use a separate random 32-byte hex value for each blank secret. MySQL binds to `127.0.0.1:3307`. The volume retains data across `docker compose down`. Changing a password in the file does not rotate it on an initialized volume.

### 2. Start the API

```powershell
Set-Location backend
.\mvnw.cmd spring-boot:run
```

On macOS or Linux use `./mvnw spring-boot:run`. The default local profile loads the root `.env`. Flyway runs before Hibernate validates the schema. Check [health](http://localhost:8080/actuator/health), [Swagger UI](http://localhost:8080/swagger-ui/index.html) or [OpenAPI JSON](http://localhost:8080/v3/api-docs).

### 3. Start the web app

In a second terminal from the repository root, run the following and open [localhost:5173](http://localhost:5173).

```sh
cd frontend
npm ci
npm run dev
```

### Environment variables

| Variable | Purpose |
| --- | --- |
| `MYSQL_DATABASE`, `MYSQL_USER` | Database and application user. Local defaults are `banking_db` and `banking_app`. |
| `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Distinct MySQL initialization secrets. The API uses the application user. |
| `MYSQL_HOST_PORT` | Local host port, default `3307`. |
| `JWT_SECRET` | Required 64 hex characters generated from 32 random bytes. Use independent, stable keys per environment. |
| `JWT_ISSUER`, `JWT_AUDIENCE` | Default to `banking-api` and `banking-web`. |
| `CORS_ALLOWED_ORIGINS` | Comma-separated exact origins. Use `http://localhost:5173` locally and the HTTPS frontend origin in production. |
| `VITE_API_BASE_URL` | Public build-time URL including `/api/v1`. Locally use `http://localhost:8080/api/v1`. Never place secrets in Vite variables. |
| `SPRING_PROFILES_ACTIVE`, `PORT` | The API container selects `prod`. The HTTP port defaults to 8080 and can be set by the host. |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Production JDBC URL and application credentials. Use private DNS and encrypted transport. |
| `APP_RAILWAY_EDGE` | Enable only behind trusted Railway ingress. The default uses the socket address. |

## REST API

The base URL is `https://api-production-92b3d4e7.up.railway.app/api/v1`. Register and login are public. All other routes below require `Authorization: Bearer <accessToken>`. Send JSON for POST requests.

| Method | Path | Result |
| --- | --- | --- |
| POST | `/auth/register` | Create a profile with `fullName`, `email` and `password` |
| POST | `/auth/login` | Exchange email and password for a 30-minute token and profile |
| GET | `/auth/me` | Read the authenticated profile |
| POST | `/accounts` | Open an account with `accountName` and string `initialBalance` |
| GET | `/accounts` | List owned accounts and total balance |
| GET | `/accounts/{accountId}` | Read an owned account |
| POST | `/transfers` | Move INR using a UUID `Idempotency-Key` header |
| GET | `/accounts/{accountId}/transactions` | Read account-specific history |
| GET | `/transactions` | Read combined activity |
| GET | `/transactions/{referenceNumber}` | Retrieve a receipt as either participant |

History defaults to `?page=0&size=10`. Maximum size is 100. Results sort by creation time descending, then ID descending. The public health route is `GET /actuator/health`, outside the API prefix.

**Example transfer** — Replace the example ID and account number with those from the walkthrough. Generate a fresh UUID for each intended transfer. Keep monetary values as decimal strings with at most two fractional digits.

```http
POST /api/v1/transfers
Authorization: Bearer <accessToken>
Idempotency-Key: <new-uuid>
Content-Type: application/json

{
  "sourceAccountId": 1,
  "destinationAccountNumber": "001234567890",
  "amount": "125.25",
  "description": "Shared expenses"
}
```

Invalid requests return 400, missing or expired authentication returns 401, and unavailable accounts or receipts return 404. Duplicate registration or a conflicting key returns 409. Insufficient funds, self-transfers and balance overflow return 422.

## Verification

Run these from the repository root with Docker running. Stop any existing local API before rebuilding the JAR. On Unix replace `.\mvnw.cmd` with `./mvnw`.

```powershell
Set-Location backend
.\mvnw.cmd clean verify
Set-Location ../frontend
npm ci
npm run lint
npm test
npm run build
npm run test:e2e
```

The backend suite uses a disposable MySQL 8.4 container. For browser tests, keep Compose MySQL running and use local URLs. Playwright starts the packaged API and Vite if needed. It leaves synthetic records in local MySQL. Set `BROWSER_CHANNEL=msedge` for installed Edge.

| Release checks | Observed result |
| --- | --- |
| Maven verification | 66 passed, including authorization, input validation, rollback, concurrent transfers, replay and throttling |
| Node unit tests | 3 passed for money formatting, validation and retry payloads |
| Playwright | 4 passed for registration, session handling, transfers, mobile navigation and cross-user history |
| ESLint and Vite production build | Passed |

[GitHub Actions](.github/workflows/ci.yml) runs Maven verification, frontend lint, unit tests and the build. Browser journeys run separately. The live smoke test also checked balance and receipt persistence after an API restart.

## Deployment

```mermaid
flowchart LR
    Browser["Reviewer browser"] -->|HTTPS assets and SPA routes| Web["Vercel Hobby · React dist"]
    Browser -->|HTTPS REST| API["Railway · Spring Boot prod"]
    API -->|Private network · JDBC| DB[("Railway · MySQL 8.4")]
    DB --- Volume["Persistent volume · 500 MB"]
```

Release builds use committed files from `main`. Publishing is manual. The frontend builds from `frontend/` with Node 24. [Vercel routing](frontend/vercel.json) serves deep links and sets response headers. Vite adds a connection policy for the configured API origin.

Railway builds the [API image](backend/Dockerfile) from `backend/` with a 192 MB Java heap limit and a three-connection database pool. The service checks `/actuator/health` with a 180-second timeout. The [MySQL image](deploy/mysql/Dockerfile) uses a 32 MB InnoDB buffer pool and stores data under `/var/lib/mysql`. Keep the database private and verify the health settings on Railway after publishing.

## Limitations

- The simulator allows user-defined opening balances. It has no payment gateway, real settlement or identity verification. Do not enter sensitive information.
- Access tokens live in browser memory. Reloading or signing out clears the session. Issued tokens remain valid until expiry. Production Swagger is disabled.
- Registration and login allow 10 and 15 attempts respectively per client per fixed minute. The bounded counters reset on process restart. The deployed instance relies on Railway setting `X-Real-IP`. Multiple replicas would require coordinated limits.
- The demo uses Vercel Hobby and Railway trial credits. Availability depends on remaining credits, storage, idle behavior and provider limits. Cold starts can delay requests. The single database volume is a capacity and availability constraint.
