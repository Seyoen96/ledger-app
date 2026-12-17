# Ledger App
![CI](https://github.com/Seyoen96/ledger-app/actions/workflows/ci.yml/badge.svg)

A transaction-processing backend that moves money between accounts with strong consistency guarantees. The focus is on correctness under concurrency and retries: double-entry ledger records, idempotent requests, and safe concurrent updates.

> Scope: this is a learning and portfolio project. It implements the core of account transfers and ledger bookkeeping. Real-world integrations, regulation, and currency conversion are out of scope.

## Tech Stack

- Kotlin, Spring Boot, Spring Data JPA
- PostgreSQL with Flyway migrations
- Docker Compose for local infrastructure
- React + TypeScript (frontend)
- GitHub Actions for CI

## Highlights

- **Double-entry ledger.** Every deposit, withdrawal, and transfer writes a balanced debit and credit in one transaction. Balances can be checked against the ledger with plain SQL, and the balances of a currency always sum to zero.
- **Safe under concurrency.** Accounts are locked in a fixed order, so simultaneous and opposite-direction transfers neither lose updates nor deadlock. In a baseline measurement with optimistic locking alone, only one of eight simultaneous requests succeeded and opposite transfers deadlocked; with ordered locks, (all eight succeed with no deadlocks: replace with your measured result).
- **Safe to retry.** Requests accept an `Idempotency-Key`. Duplicates, even simultaneous ones, move money exactly once, enforced by a database unique constraint.
- **Tested against real PostgreSQL** with Testcontainers, including multi-threaded concurrency tests. CI builds, lints, and tests the backend and the frontend on every push.
- **Money never touches floating point** in the UI: amounts travel as strings.

## Screens

![Account screen](docs/images/account.png)

- Create an account in NOK, EUR, USD, or KRW and open it by id
- Deposit, withdraw, and transfer to another account; every request carries an idempotency key
- Browse the ledger history with pagination

## Getting Started

Requirements: JDK 25, Docker, Node.js (LTS)

```bash
# 1. Start PostgreSQL
docker compose up -d

# 2. Start the backend (http://localhost:8080)
cd backend
./gradlew bootRun

# 3. Start the frontend (http://localhost:5173) in another terminal
cd frontend
npm install
npm run dev
```

To run the backend in a container instead:

```bash
docker compose --profile app up --build -d
```

## API

| Method | Path | Description |
|---|---|---|
| POST | `/api/accounts` | Create an account |
| GET | `/api/accounts/{id}` | Get an account |
| POST | `/api/accounts/{id}/deposits` | Deposit money into an account |
| POST | `/api/accounts/{id}/withdrawals` | Withdraw money from an account |
| POST | `/api/transfers` | Transfer money between two user accounts |
| GET | `/api/accounts/{id}/entries?page=&size=` | Paginated ledger history, newest first |

Errors follow RFC 7807 problem details.

### API documentation

Swagger UI is served at `http://localhost:8080/swagger-ui/index.html` and the OpenAPI document at `/v3/api-docs`.


### Idempotency

Deposits, withdrawals, and transfers accept an optional `Idempotency-Key` header (1 to 64 characters). Repeating a request with the same key and the same parameters returns the original result with `200 OK` and an `Idempotent-Replayed: true` header instead of moving money again. Reusing a key with different parameters returns `422`.

Swagger UI: http://localhost:8080/swagger-ui/index.html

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
- **Deposits and withdrawals are transfers with a per-currency system account.** Every movement of money produces exactly two ledger entries. The system account is the only account allowed to go negative, enforced by a database constraint and a partial unique index.
- **Expected business failures are values, not exceptions.** An insufficient-funds withdrawal returns a sealed result, is recorded as a FAILED transfer, and is reported as HTTP 422. Programming errors use exceptions.
- **Ledger invariants can be checked with SQL.** Each transfer's debits equal its credits, and every account balance equals the sum of its ledger entries.
- **User transfers only involve user accounts.** System accounts are used only by deposits and withdrawals, which keeps the "money enters or leaves the system" paths explicit.
- **Failed attempts are recorded.** An insufficient-funds transfer is stored as FAILED with no ledger entries, so balances and the ledger stay consistent while the attempt remains auditable.
- **Pagination uses a custom response and a capped page size** (at most 100), ordered by creation time with the id as a tie-breaker. The query is backed by a composite index on `(account_id, created_at DESC)`.
- **Concurrent updates to the same account currently map to HTTP 409** through the version column. The deliberate locking strategy, including lock ordering to avoid deadlocks, is planned.
- **Idempotency is enforced by the database.** The key has a UNIQUE constraint, so two simultaneous requests with the same key cannot both succeed. The loser's insert fails and the request is replayed from the winner's committed result. The handling lives outside the transaction because a failed insert aborts it.
- **A key is bound to its request.** Reusing it with a different source, destination, or amount is rejected with 422 rather than silently returning a mismatched result.
- **Only completed transfers store the key.** A request rejected for insufficient funds moves no money and can be retried with the same key.
- **Known limitations:** keys are global (there is no per-client scope until authentication exists) and never expire.
- **Accounts are locked pessimistically, always in ascending id order.** Each transfer takes `SELECT ... FOR UPDATE` row locks on the accounts it touches, sorted by id. A fixed global order removes the circular waits that caused deadlocks between opposite-direction transfers. The version column stays as a safety net.
- **Why not optimistic locking alone:** in a baseline measurement, only one of eight simultaneous requests succeeded in every scenario, and opposite-direction transfers deadlocked in four of five runs. Locking makes concurrent requests wait their turn instead of failing.
- **Reading before locking:** the currency and system account are looked up with scalar queries so a stale entity is never cached before the locking read.
- **Ledger invariant:** within one currency, all account balances sum to zero, because every transfer debits one account and credits another.
- **The system account is sharded.** Each currency has eight system accounts. A deposit or withdrawal uses the one selected by the user account id modulo the shard count, so unrelated users lock different rows instead of queueing on a single one. The per-currency balance sum is still zero, and system balances are summed across shards.
- **Trade-offs of sharding:** the shard count is fixed by a migration, an uneven id distribution can still produce collisions, and reporting has to sum the shards. The alternative I considered was not storing a system balance at all and deriving it from the ledger.
- **Money is transported as strings.** The API returns and accepts amounts as JSON strings, and the frontend never converts them to floating-point numbers. JavaScript parses JSON numbers as doubles, which cannot represent most decimal fractions exactly.
- **The UI sends an idempotency key with every deposit and withdrawal.** The key is reused when the same input is retried and replaced as soon as the input changes, so retrying after a network failure cannot move money twice.
- **Server data is fetched with TanStack Query.** After a deposit or withdrawal the account and history queries are invalidated, so the screen always shows server state instead of a locally computed balance.

## Testing

Integration tests run against a real PostgreSQL started by Testcontainers, so check constraints and the Flyway migrations are exercised exactly as in production. They cover transfers, the failed-transfer path, validation rules, ledger consistency (each account's balance equals the sum of its ledger entries), and pagination. Docker must be running.

Idempotency is covered by tests for replays, key reuse with different parameters, requests without a key, retries after a failed attempt, and a concurrent test where eight threads send the same request at once and money moves exactly once.

Concurrency tests release several threads at the same instant and assert that simultaneous transfers all succeed without conflicts or deadlocks, that a race for the last funds never overdraws an account, and that balances always match the ledger and sum to zero per currency.

Frontend: unit tests cover the money helpers, including values a floating-point number cannot represent (`npm test` in `frontend`). CI lints, tests, and builds both the backend and the frontend on every push.

## How I Used AI Tools

I built this project with AI assistance, mainly Claude. AI helped with planning, Kotlin idioms, first drafts, and debugging; design decisions, review, and verification are mine, and I do not commit anything I cannot explain. Generated code is checked with Hibernate schema validation, unit and integration tests, SQL invariants (debits equal credits, balances equal ledger sums), and manual API checks.

I also caught real issues in AI-assisted work, such as a wrong package name that made Spring silently ignore a controller, and a schema migration that was missing from Git. Details: [docs/ai-workflow.md](docs/ai-workflow.md).

## Known Limitations

- There is no authentication yet, so every account is reachable by id
- Idempotency keys are global and never expire, and system account shards are fixed by a migration
- There is no account listing endpoint, so the UI opens accounts by id
- The project is built for local use and is not deployed

## Roadmap

- Deposits, withdrawals, and transfers with ledger entries
- Idempotency and concurrency control
- Frontend
- Optional: authentication and deployment
