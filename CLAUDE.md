# Project guide for AI assistants

## Architecture
Controller -> Service -> Repository. Entities are never returned from controllers; use DTOs.

## Commands
- Run DB: `docker compose up -d`
- Run app: `cd backend && ./gradlew bootRun`
- Test: `cd backend && ./gradlew test`

## Conventions
- Money is BigDecimal, compared with compareTo; never use floating point
- Expected business failures are sealed result types; programming errors are exceptions
- Schema changes only via new Flyway migrations; never edit an applied one
- JPA entities are regular classes, not data classes
- Main package: com.ledger.ledger_backend
- Docker must be running (Testcontainers)
- Account rows are locked with SELECT ... FOR UPDATE in ascending id order; never lock accounts in any other order
- Deposits and withdrawals use one of several system accounts per currency, chosen by user account id modulo the number of shards
- Frontend: `cd frontend && npm run dev` (proxies /api to port 8080). API docs: /swagger-ui/index.html
- Money is a string in the frontend and in API responses; never convert it to a JavaScript number
- Frontend checks: `cd frontend && npm run build`
- Frontend checks before committing: `cd frontend && npm run lint && npm test && npm run build`