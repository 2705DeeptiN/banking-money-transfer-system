# Banking Money Transfer System

A hiring assignment for a simulated banking application. All funds are fictional. No payment gateway or real bank is involved.

**Status** — Registration, login and authenticated profile retrieval are available through the API. The frontend remains a placeholder. Account features and deployment are pending.

## Planned user journey

1. Register and sign in.
2. Create an account with a non-negative opening balance in INR.
3. Transfer money from an owned account to a different account using its account number.
4. Review the updated balance and transaction history.

Only the owner can access an account's balance and history. Transfers that exceed the available balance must leave both accounts unchanged.

## Planned stack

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
4. From `frontend` in a second terminal, run `npm ci` and `npm run dev`. Open [the placeholder](http://localhost:5173).
5. Check [health](http://localhost:8080/actuator/health), [Swagger UI](http://localhost:8080/swagger-ui/index.html) and [OpenAPI](http://localhost:8080/v3/api-docs). Flyway applies V1 to create the users table.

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

## Verification

Run `.\mvnw.cmd clean verify` in `backend` with Docker running. The test profile uses disposable MySQL 8.4 through Testcontainers, separate from Compose. In `frontend`, run `npm ci`, `npm run lint` and `npm run build`. Pull requests to develop and main run both jobs.

## Deployment preflight

- Vercel project root is `frontend`. Use Node 24, `npm run build`, output `dist` and a public HTTPS `VITE_API_BASE_URL` ending in `/api/v1`. Never expose credentials in Vite variables. Confirm Hobby usage eligibility before publishing.
- Railway API root is `backend`. Use Java 21, `SPRING_PROFILES_ACTIVE=prod`, a private MySQL 8.4 JDBC `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and exact HTTPS `CORS_ALLOWED_ORIGINS` separated by commas. Use provider-supplied `PORT` and health path `/actuator/health`. Production disables Swagger and limits the pool to three connections.
- Keep MySQL private with a persistent volume. Check actual account credits, resource limits, database storage, cold starts and memory before deployment. No services are provisioned by this setup.
