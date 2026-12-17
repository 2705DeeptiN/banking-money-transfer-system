# Project plan

## Scope and acceptance criteria

The first release supports registration, login, account creation, balances, transfers and account history. Use simulated INR only. Exclude payment integrations, account deletion, direct balance edits and subsequent deposits or withdrawals.

- A user may open multiple accounts. Generate unique 12-digit account numbers and preserve leading zeroes.
- Accept a zero opening balance. Record positive opening funding in the same transaction as account creation.
- Allow transfers to another owned account or another user's account. Require ownership of the source and keep the recipient's private data inaccessible.
- Accept positive amounts up to the available balance, including the exact remaining balance. Reject self-transfers, invalid recipients, overflow and more than two decimal places.
- Show a committed transfer as a debit to the sender and a credit to the recipient. Show internal transfers once in combined activity. Exclude failed attempts from financial history.

## Architecture

Use a monorepo with a React, Vite and Tailwind frontend and a Java 21 Spring Boot modular monolith built with Maven. Organize modules by authentication, user, account, transfer and transaction history. Separate controllers, request and response DTOs, business services, repositories and JPA entities. Centralize configuration, validation errors and exception handling.

Spring Security verifies short-lived signed bearer JWTs. Store tokens in browser memory and hash passwords with BCrypt. Derive ownership from the authenticated principal. Scope reads to the owner and restrict receipts to participants. Keep secrets in environment variables and provide safe placeholders in a later configuration milestone.

## Persistence and transfer integrity

Use Flyway migrations and Hibernate schema validation with MySQL 8.4 InnoDB. Store UTC timestamps. Represent money as decimal strings over HTTP, BigDecimal in Java and DECIMAL(19,2) in MySQL.

| Table | Key data and constraints |
| --- | --- |
| users | ID, full name, unique normalized email, password hash, timestamps |
| accounts | ID, owner foreign key, unique account number, name, non-negative balance, INR currency, timestamps |
| transactions | ID, unique reference, source and destination foreign keys, initiator, type, positive amount, description, idempotency key, creation time |

Opening balances have no source. Transfers require distinct accounts and a non-null request key. Index both account directions by creation time and ID for stable pagination.

Within one database transaction, acquire both account write locks in ascending ID order, validate ownership and current balances, debit, credit and insert one immutable transaction. Roll back all changes on failure.

Enforce a unique database constraint on initiator and idempotency key. Compare the canonical request fields on replay. Return the original receipt for a match and HTTP 409 for a mismatch. If concurrent submissions race, roll back the losing transaction before reading the committed result in a fresh transaction. Recheck for a completed replay before returning a balance failure after waiting on locks.

## REST contract

Use the /api/v1 prefix. Document requests, responses and consistent error codes with OpenAPI. Only registration and login are public business endpoints.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | /auth/register | Register |
| POST | /auth/login | Issue access token |
| GET | /auth/me | Current identity |
| POST | /accounts | Create account |
| GET | /accounts | Owned accounts and total |
| GET | /accounts/{id} | Account details |
| GET | /accounts/{id}/transactions | Paginated account history |
| POST | /transfers | Transfer with Idempotency-Key |
| GET | /transactions | Combined activity |
| GET | /transactions/{referenceNumber} | Authorized receipt |

## Delivery milestones

1. Initialize the repository and publish main and develop.
2. Establish the build, CI, Docker Compose and configuration. Map local MySQL host port 3307 to container port 3306. Verify free deployment eligibility, memory, persistent storage and availability on Vercel and Railway.
3. Implement registration, login and authorization.
4. Implement account creation, opening funding and balance queries.
5. Implement atomic transfers with concurrency-safe idempotency.
6. Expose paginated history and receipts.
7. Integrate the responsive frontend.
8. Verify correctness, authorization, concurrency and browser workflows.
9. Deploy and smoke-test the application.
10. Complete setup instructions, usage examples, testing documentation and release checks.

Prioritize mandatory flows over optional enhancements. Use feature branches from develop, verified Conventional Commits and pull requests. Release through a develop-to-main pull request. Stop for approval between phases.

## Verification priorities

Use JUnit and Mockito for business rules and MockMvc with real MySQL 8.4 Testcontainers for API and persistence checks. Verify isolation between users, rollback after insert failure, balance conservation, opposite-direction transfers and simultaneous duplicate submissions. With 1,000 INR available, ten independent concurrent requests for 200 INR must produce exactly five successful transfers and a zero source balance.
