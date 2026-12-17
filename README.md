# Banking Money Transfer System

A hiring assignment for a simulated banking application. All funds are fictional. No payment gateway or real bank is involved.

**Status** — The API supports authentication, INR accounts, balances, atomic transfers, transaction history and receipts. Harbor is the responsive simulator frontend. Deployment is pending.

## User journey

1. Register and sign in.
2. Create an account with a non-negative opening balance in INR.
3. Transfer money from an owned account to a different account using its account number.
4. Review the updated balance and transaction history.

Only the owner can access an account's balance and history. Transfers that exceed the available balance must leave both accounts unchanged.

## Stack

| Area | Tools |
| --- | --- |
| Web | React, Vite, Tailwind CSS |
| API | Java 21, Spring Boot, Maven, Spring Security, JWT, BCrypt, OpenAPI |
| Data | MySQL 8.4 LTS, Spring Data JPA, Hibernate, Flyway |
| Verification | JUnit, Mockito, MockMvc, Testcontainers |
| Delivery | Docker Compose, GitHub Actions, Vercel, Railway |

See the [project plan](docs/project-plan.md) for business rules, API boundaries, concurrency safeguards and milestones.

## Run locally

Use Java 21, Docker with Compose, and Node.js 24 with npm. Run the following from the repository root in PowerShell.

1. If missing, copy `.env.example` to `.env`. Configure JWT_SECRET as described below. Fill both password fields with distinct, randomly generated hex strings before the first start. Keep the file private. MySQL applies these values when initializing the volume. Editing them later does not rotate credentials in an existing volume.
2. Run `docker compose up -d --wait`. MySQL listens on 127.0.0.1 port 3307. Use `docker compose down` to stop it while preserving the named volume.
3. From `backend`, run `.\mvnw.cmd spring-boot:run`. The local profile loads the root environment file. On Unix use `./mvnw`.
4. From `frontend` in a second terminal, run `npm ci` and `npm run dev`. Open [Harbor](http://localhost:5173).
5. Check [health](http://localhost:8080/actuator/health), [Swagger UI](http://localhost:8080/swagger-ui/index.html) and [OpenAPI](http://localhost:8080/v3/api-docs). Flyway applies V1 through V4 for users, accounts, transactions and history indexes.

## Using Harbor

Register a test profile or sign in. Create an INR account from the dashboard. To try a transfer, open a second account, copy its 12-digit account number, select the source, enter the recipient and amount, then review and confirm. The receipt links back to updated balances. Open History to filter by account, page through activity or view a receipt.

The browser holds the access token in memory. Refreshing the tab, signing out or reaching the 30-minute session limit requires signing in again. The frontend uses the root environment file for the public `VITE_API_BASE_URL`. Never put secrets in public frontend variables.

If a response is lost, use Retry transfer in the same session. Harbor reuses the original UUID and payload. The pending attempt survives navigation within the app but is cleared on reload or sign-out. After losing a session, check history before submitting another transfer.

### Frontend verification

Run `npm test` from `frontend` for exact INR formatting, amount validation and immutable transfer attempts. For the Chrome journey, start local Compose MySQL, run `./mvnw clean verify` in `backend` to create the executable JAR, and run `npm run test:e2e` in `frontend` after `npm ci`. Have Java 21 and Chrome available. Set `BROWSER_CHANNEL=msedge` to use installed Edge instead. Use only a local test database and the local API URL.

Playwright starts the API and Vite if needed and creates synthetic users, accounts and transfers that remain in local MySQL. It discards one successful transfer response to exercise exact-key retry and checks the resulting balances and history. Browser screenshots are written to the ignored `frontend/test-results` directory.

## Authentication

Set `JWT_SECRET` to 32 cryptographically random bytes encoded as 64 hex characters. Keep the key stable across restarts. For local development, after copying the template, run this once from the repository root in PowerShell 7 to fill the blank entry without displaying the key.

```powershell
$settings = Get-Content .env -Raw
if ($settings -match '(?m)^JWT_SECRET=\r?$') {
    $key = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    $settings -replace '(?m)^JWT_SECRET=\r?$', "JWT_SECRET=$key" | Set-Content .env -NoNewline -Encoding utf8
}
```

Set production values using the hosting environment. Use a different secret per environment. Never put a signing key in a frontend variable. Issuer and audience default to `banking-api` and `banking-web` and can be set with `JWT_ISSUER` and `JWT_AUDIENCE`.

Use HTTPS outside local development. These examples use placeholder values. Use a unique test password of at least 10 characters and at most 72 UTF-8 bytes. Email addresses are trimmed and converted to lowercase. Passwords are preserved as entered and hashed with BCrypt.

### Register

```http
POST /api/v1/auth/register
Content-Type: application/json

{"fullName":"Example User","email":"user@example.com","password":"<your-test-password>"}
```

Returns 201 with the user ID, full name and normalized email. Duplicate addresses return 409, including concurrent requests. Invalid inputs return 400.

### Sign in

```http
POST /api/v1/auth/login
Content-Type: application/json

{"email":"user@example.com","password":"<your-test-password>"}
```

Returns 200 with `accessToken`, `tokenType` (Bearer), `expiresIn` (1800 seconds) and `user`. An unknown email and an incorrect password both return 401 with `INVALID_CREDENTIALS`.

### Read your profile

```http
GET /api/v1/auth/me
Authorization: Bearer <access-token>
```

Returns 200 with the current profile. The signed HS256 token identifies the user by immutable ID. Missing, malformed, expired or incorrectly signed tokens and invalid issuer or audience return 401. Sign in again after expiration. Do not log or commit tokens.

## INR accounts

All three routes require the bearer token from login. The server obtains the owner from the signed user ID. The account number is a 12-digit string that may start with zero. Use the numeric account ID for detail requests.

| Method | Endpoint | Successful response |
| --- | --- | --- |
| POST | `/api/v1/accounts` | 201 with the new account |
| GET | `/api/v1/accounts` | 200 with owned accounts and their combined balance |
| GET | `/api/v1/accounts/{accountId}` | 200 with one owned account |

```http
POST /api/v1/accounts
Authorization: Bearer <access-token>
Content-Type: application/json

{"accountName":"Savings","initialBalance":"1250.50"}
```

Use a trimmed name of 1 to 60 characters. Supply a non-negative decimal string with up to 17 integer digits and at most two fractional digits. Invalid requests return 400. Missing or invalid credentials return 401. Accessing another user's account returns the same 404 as a missing account.

Example list response after opening one account:

```json
{
  "totalBalance": "1250.50",
  "currency": "INR",
  "accounts": [
    {
      "id": 1,
      "accountNumber": "000123456789",
      "accountName": "Savings",
      "balance": "1250.50",
      "currency": "INR",
      "createdAt": "2026-12-17T10:00:00Z"
    }
  ]
}
```

The API uses BigDecimal and MySQL DECIMAL(19,2). Positive funding creates one OPENING_BALANCE entry in the same transaction as the account. Zero funding creates no entry. Hibernate treats opening entries as immutable and the writer exposes only inserts. MySQL prevents duplicate openings. Database administrators with write access can still change records directly.

The server uses SecureRandom and a unique index for account numbers. After a collision it retries in a fresh transaction, up to five attempts in total. Exhaustion returns 503.

## Transfer INR

Use an account ID you own and a different account's 12-digit number. The recipient may belong to you or another user. Generate a new UUID for each intended transfer and keep that UUID for all retries.

```http
POST /api/v1/transfers
Authorization: Bearer <access-token>
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
Content-Type: application/json

{
  "sourceAccountId": 1,
  "destinationAccountNumber": "123456789012",
  "amount": "500.00",
  "description": "Example transfer"
}
```

The amount must be a positive decimal string with at most 17 integer digits and two decimal places. Description is optional and limited to 255 characters. The following example shows the 201 receipt.

```json
{
  "referenceNumber": "77e5fe61-8a66-46af-9651-bc358f028abb",
  "status": "SUCCESS",
  "sourceAccountNumber": "000123456789",
  "destinationAccountNumber": "123456789012",
  "amount": "500.00",
  "currency": "INR",
  "description": "Example transfer",
  "createdAt": "2026-12-17T13:00:00Z"
}
```

| Status | Meaning |
| --- | --- |
| 201 | Committed transfer or replay of the same receipt |
| 400 | Invalid input or missing or malformed UUID |
| 401 | Authentication required |
| 404 | Source missing or inaccessible, or recipient missing |
| 409 | Key already committed with different details |
| 422 | Same account, insufficient funds or destination overflow |
| 503 | Lock failure. Retry with the same key and body |

### Atomicity and retries

The transaction uses READ COMMITTED and two primary-key pessimistic write locks in ascending account ID order. Initial lookups use scalar values to avoid caching stale balances. After acquiring both locks, the service checks the key again before evaluating balances. JPA updates and the JDBC ledger insert share the database transaction.

The unique index on initiating user and key arbitrates concurrent requests, including requests with disjoint account pairs. On duplicate insertion the failed transaction rolls back before a fresh transaction reads the winning receipt. Amounts are compared at two decimal places. Source ID, recipient number and description must match. Missing and null descriptions are equivalent. Failed transfers leave no committed key or balance change.

Run `./mvnw clean verify` from `backend` with Docker available. The MySQL tests coordinate parallel workers, force a unique-key collision after both pairs have flushed, inject a failure after insertion and hold an actual row lock to verify retry behavior.

## Transaction history and receipts

Send the login token in the Authorization header for each request. Use your numeric account ID for the account route and the UUID returned by a transfer or history item for the receipt route.

```http
GET /api/v1/accounts/1/transactions?page=0&size=10
Authorization: Bearer <access-token>

GET /api/v1/transactions?page=0&size=10
Authorization: Bearer <access-token>

GET /api/v1/transactions/77e5fe61-8a66-46af-9651-bc358f028abb
Authorization: Bearer <access-token>
```

Both lists start at page 0 and default to 10 records. The allowed size is 1 through 100. Results use descending UTC creation time, then descending transaction ID for ties. Empty pages return an empty content array. Invalid pagination returns 400. The receipt returns one item in the same format as combined activity.

| Event | Account history | Combined activity and receipt |
| --- | --- | --- |
| Positive opening balance | CREDIT | CREDIT |
| Payment to another user | DEBIT | DEBIT |
| Payment from another user | CREDIT | CREDIT |
| Transfer between your accounts | DEBIT at source, CREDIT at destination | INTERNAL once |

For example, a recipient with one incoming transfer sees this combined activity.

```json
{
  "content": [{
    "referenceNumber": "77e5fe61-8a66-46af-9651-bc358f028abb",
    "type": "TRANSFER",
    "direction": "CREDIT",
    "amount": "500.00",
    "currency": "INR",
    "sourceAccountNumber": "000123456789",
    "destinationAccountNumber": "123456789012",
    "description": "Example transfer",
    "createdAt": "2026-12-17T13:00:00Z"
  }],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
}
```

Opening balances have a null source account number. Zero funding and failed transfers add no entries. Both participants can retrieve a shared transfer. Missing and inaccessible accounts or receipts return 404. Responses omit balances, private profile data and idempotency keys.

Flyway V4 indexes each account direction by account ID, creation time and transaction ID. Read-only queries deduplicate visible IDs before pagination, join the account numbers for the page and skip a separate count when the page already determines the total.

## Security and transfer recovery

- Each API process allows 15 login attempts and 10 registration attempts per client per fixed minute, including invalid requests. A full table of 4,096 peer and endpoint combinations rejects new keys until rollover. HTTP 429 includes a Retry-After delay in seconds. Restarting the process resets counters.
- The API uses the socket peer by default. Set `APP_RAILWAY_EDGE=true` only on the Railway API behind its public ingress with no untrusted direct connections. This uses [Railway X-Real-IP](https://docs.railway.com/networking/public-networking/specs-and-limits) for throttling only. Missing or ambiguous addresses share one quota. Verify header replacement after changing proxies. Multiple instances and distributed attacks require controls beyond this local limit.
- Use exact HTTPS browser origins in production. Keep request bodies, authorization headers, SQL bindings and database diagnostics out of logs. The login response contains the bearer token. Logout clears browser memory and an issued token remains valid until its 30-minute expiry.
- If a transfer response is lost, retry the same request with the original idempotency key. Check History before starting a new transfer, especially after a reload or session expiry.

## Verification

Run `.\mvnw.cmd clean verify` in `backend` with Docker running. The test profile uses disposable MySQL 8.4 through Testcontainers, separate from Compose. In `frontend`, run `npm ci`, `npm run lint` and `npm run build`. Pull requests to develop and main run both jobs.

## Deployment preflight

- Vercel project root is `frontend`. Use Node 24, `npm run build`, output `dist` and a public HTTPS `VITE_API_BASE_URL` ending in `/api/v1`. Never expose credentials in Vite variables. The SPA rewrite in `frontend/vercel.json` routes deep links to the app. Vite adds a second CSP at build time that restricts connections to the configured API origin. Verify assets, deep links and headers on the host. Confirm Hobby usage eligibility before publishing.
- Railway API root is `backend`. Use Java 21, `SPRING_PROFILES_ACTIVE=prod`, a private MySQL 8.4 JDBC `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and exact HTTPS `CORS_ALLOWED_ORIGINS` separated by commas. Use provider-supplied `PORT` and health path `/actuator/health`. Production disables Swagger and limits the pool to three connections.
- Keep MySQL private with a persistent volume. Check actual account credits, resource limits, database storage, cold starts and memory before deployment. Local smoke settings for a small instance were `-Xmx192m -XX:ActiveProcessorCount=1 -XX:+UseSerialGC` for Java and `--performance-schema=OFF --innodb-buffer-pool-size=32M --max-connections=15 --innodb-redo-log-capacity=32M` for MySQL. Recheck under load and monitor disk growth. Disabling performance schema reduces diagnostics. The two Dockerfiles use these settings.

### Deployment sequence

1. Check account eligibility, remaining free credits and volume availability. Stop if billing is required.
2. Build the database from `deploy/mysql` as its own service. Attach an empty persistent volume at `/var/lib/mysql` before startup. Set `MYSQL_DATABASE`, a dedicated non-root `MYSQL_USER`, and independent random `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD`. Keep port 3306 private. Do not import local data.
3. Reserve the public frontend and API domains. Use the API service directory `backend` as the build context, including `railway.json`. Use a JDBC URL like `jdbc:mysql://mysql.railway.internal:3306/banking?sslMode=REQUIRED` with the actual private DNS name and database. Reference the database user and password through service variables. Generate a separate 32-byte random hex `JWT_SECRET`. Set the exact frontend HTTPS origin with no trailing slash. Start only after MySQL is ready. Verify Flyway V1–V4 and the health check.
4. Set the public API base URL in the Vercel production environment before building. Production must be accessible without provider login. Keep protection on unrelated environments. Verify a direct visit to `/history`, test transfers with synthetic accounts, then restart the API and check persistence. Inspect usage, logs and proxy throttling before sharing.
