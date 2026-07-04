# MyBank - Customer Transaction History API

Spring Boot REST API for managing bank customers, accounts, and transaction history.

## How to run locally

**Prerequisites:** Java 21+, Maven 3.8+

```bash
mvn spring-boot:run
```

The app starts on **http://localhost:8080**.

| URL | Purpose |
|-----|---------|
| `http://localhost:8080/swagger-ui.html` | Swagger UI |
| `http://localhost:8080/h2-console` | H2 database console |
| `http://localhost:8080/api/v1/...` | REST endpoints |

**H2 console login:**
- JDBC URL: `jdbc:h2:mem:testdb`
- Username: `sa`
- Password: `password`

### Run the tests

```bash
mvn test
```

22 tests across 3 test classes (7 unit + 10 WebMVC + 5 integration).

## Architecture

```
Controller -> Service -> Repository -> H2 (JPA/Hibernate)
```

- **Controllers** are thin HTTP translators. No business logic, no repository calls.
- **Services** own all business rules: balance updates, customer status checks, `@Transactional` boundaries.
- **Repositories** are Spring Data JPA interfaces. The summary query runs entirely in JPQL so no rows are loaded into memory just to be summed.

## Design decisions

### Why `spring.jpa.open-in-view=false`

OSIV keeps a Hibernate session open for the entire HTTP request, well past the end of the service method. This causes two problems in production:

1. **Lazy-loading outside the transaction.** Any association accessed during serialisation fires an extra SQL query with no dirty-checking, no batching, and no transaction guarantees. In a `Customer -> accounts -> transactions` structure this can easily turn one request into dozens of queries.

2. **Connections held too long.** With OSIV on, a JDBC connection stays checked out for the full request lifetime including serialisation, logging, and anything else that runs after the service returns. Under load the connection pool exhausts fast.

Setting `open-in-view=false` forces all DB access into `@Transactional` methods. A lazy-load outside a transaction throws `LazyInitializationException` immediately, which is far easier to debug than a silent N+1.

### Why `ddl-auto: create-drop`

The schema is rebuilt from JPA entity definitions on every startup and dropped on shutdown. For this assessment it means a clean state on each run and the entity model stays the single source of truth. Not suitable for production (see below).

### `@Transactional` placement

All `@Transactional` annotations are on the service layer. Each service class defaults to `@Transactional(readOnly = true)`, which reduces lock contention and lets Hibernate skip dirty-checking on reads. Write methods override this with a read-write transaction. `postTransaction` updates the account balance and saves the transaction record in one atomic unit, so a failure at any point rolls back both.

### `@Version` on `Account` (optimistic locking)

`Account` has a `@Version Long version` field. When two concurrent debits read the same balance and both try to write back a reduced value, the second write fails with `OptimisticLockingFailureException` instead of silently applying a lost update. The global exception handler returns HTTP 409 for this case. This protects balance integrity without the cost of a pessimistic lock.

### DB aggregation for the summary endpoint

`GET /api/v1/accounts/{accountId}/transactions/summary` runs a single JPQL aggregate query (`SUM`, `COUNT`, `MIN`, `MAX`). All calculation happens in the database. The result maps to a Spring Data interface projection (`TransactionSummaryProjection`) so no `Transaction` entities are hydrated.

### Pagination with `Page<T>`

The transaction list uses Spring Data's `Page<T>` and `Pageable`. The database handles offset and limit. Page size is clamped to 100 server-side. Sort order is always newest-first and is not overridable by the caller.

### Idempotency key on transaction posting 

`POST /api/v1/accounts/{accountId}/transactions` accepts an optional `Idempotency-Key` header.

- First request with a new key: processes normally and stores the key with the created transaction.
- Duplicate request with the same key and same payload: returns the original transaction response without creating another transaction.
- Same key with a different payload: returns HTTP `409` (`IDEMPOTENCY_KEY_CONFLICT`).

The key is stored in the `transactions` table and enforced with a unique constraint per account: `(account_id, idempotency_key)`.

## What I would change for production

### 1. Replace `ddl-auto: create-drop` with Liquibase migrations

Any restart currently drops all data. Production needs versioned SQL migrations tracked in source control so schema changes are auditable, reversible, and independent of deployments.

```xml
<!-- pom.xml -->
<dependency>
    <groupId>org.liquibase</groupId>
    <artifactId>liquibase-core</artifactId>
</dependency>
```

```yaml
# application.yml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
  liquibase:
    change-log: classpath:db/changelog/db.changelog-master.yaml
```

### 2. Replace H2 with PostgreSQL

H2 is only for development and tests. Production points `spring.datasource.url` at a real PostgreSQL instance with the PostgreSQL JDBC driver. Liquibase migrations would target PostgreSQL dialect.

### 3. Disable the H2 console

`/h2-console` gives unauthenticated read/write access to the database over HTTP. Set `spring.h2.console.enabled=false` in any non-local environment.

### 4. Set `show-sql=false`

`spring.jpa.show-sql=true` logs every SQL statement to stdout. In production that is noisy, leaks schema details, and adds overhead. Replace with `logging.level.org.hibernate.SQL=DEBUG` scoped to a dev profile only.

### 5. Add authentication and authorisation

All endpoints are currently open. Production needs Spring Security with JWT or OAuth 2.0 so callers are authenticated and a customer can only access their own accounts.

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/v1/customers` | Create a customer |
| `GET` | `/api/v1/customers/{customerId}` | Get customer with accounts |
| `POST` | `/api/v1/customers/{customerId}/accounts` | Open an account |
| `POST` | `/api/v1/accounts/{accountId}/transactions` | Post a credit or debit |
| `GET` | `/api/v1/accounts/{accountId}/transactions` | List transactions (paginated, filterable) |
| `GET` | `/api/v1/accounts/{accountId}/transactions/summary` | Transaction summary |

Full schemas, examples, and error responses are in Swagger UI at `/swagger-ui.html`.

## Error response shape

All errors use the same envelope:

```json
{
  "status": 422,
  "error": "INSUFFICIENT_FUNDS",
  "message": "Account has insufficient funds: balance 100.00 cannot cover a debit of 500.00",
  "timestamp": "2026-07-04T14:00:00",
  "fields": null
}
```

Validation failures also include per-field details:

```json
{
  "status": 400,
  "error": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "timestamp": "2026-07-04T14:00:00",
  "fields": {
    "email": "must be a well-formed email address",
    "amount": "amount must be greater than 0"
  }
}
```
