# Banking Money Transfer System

A hiring assignment for a simulated banking application. All funds are fictional. No payment gateway or real bank is involved.

**Status** — Repository initialized. Application code, setup commands and live links will follow in later milestones.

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
