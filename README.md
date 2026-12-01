# Ledger App

A transaction-processing backend that moves money between accounts with strong consistency guarantees. The focus is on correctness under concurrency and retries: double-entry ledger records, idempotent requests, and safe concurrent updates.

> Scope: this is a learning and portfolio project. It implements the core of account transfers and ledger bookkeeping. Real-world integrations, regulation, and currency conversion are out of scope.

## Tech Stack

- Kotlin, Spring Boot, Spring Data JPA
- PostgreSQL with Flyway migrations
- Docker Compose for local infrastructure
- React + TypeScript (frontend, planned)
- GitHub Actions for CI (planned)

## Getting Started

Requirements: JDK 25, Docker

```bash
docker compose up -d
cd backend
./gradlew bootRun
```

The API is available at `http://localhost:8080`. Health check: `/actuator/health`.

TODO: replace with a single `docker compose up` once the backend and frontend are containerized.

## API (so far)

| Method | Path | Description |
|---|---|---|
| POST | `/api/accounts` | Create an account |
| GET | `/api/accounts/{id}` | Get an account |

Errors follow RFC 7807 problem details.

## Data Model

- `accounts`: balance and currency per account, a version column for concurrency control
- `transfers`: a request to move money, with status and an idempotency key
- `ledger_entries`: two entries per transfer (a debit and a credit), forming an auditable history

Deposits and withdrawals are modeled as transfers to and from a system account, so every movement of money produces exactly two ledger entries. DEBIT means money leaving an account and CREDIT means money entering it. This is a simplification from the account holder's point of view and differs from textbook accounting conventions.

## Design Decisions

- **Flyway owns the schema.** Hibernate runs in `validate` mode, so it can never change the schema. Applied migrations are immutable; changes go into a new version.
- **Money is `NUMERIC(19,4)` in the database and `BigDecimal` in code.** Floating-point types are never used for amounts.
- **Database constraints are the last line of defense.** Balances of user accounts cannot go negative, amounts must be positive, and a transfer cannot have the same source and destination.
- **Entities reference each other by ID** instead of object associations, which avoids lazy-loading pitfalls at the cost of some convenience.
- **API DTOs are separate from entities** so internal fields such as the version are not exposed.
- TODO: pessimistic vs. optimistic locking, and why I chose one
- TODO: idempotency keys and duplicate request handling

## Testing

TODO: integration tests with Testcontainers, concurrency and idempotency tests, CI

## Roadmap

- Deposits, withdrawals, and transfers with ledger entries
- Idempotency and concurrency control
- Frontend
- Optional: authentication and deployment