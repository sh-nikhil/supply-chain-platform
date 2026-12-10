# Learning Log

One entry per step: **what** we did, **why** (and the alternative we didn't pick), and **how I'd explain it in an interview**.

---

## Phase 0: Setup

### 0.1 Toolchain
- **What:** Installed JDK 21, Maven, Docker Desktop, AWS CLI, SAM CLI, kubectl, kind and eksctl via Homebrew.
- **Why Java 21:** It's the current LTS release (long-term support, which companies standardize on). It has records for concise DTOs, virtual threads for cheap concurrency and pattern matching. Spring Boot 3 requires Java 17 or newer.
- **Gotcha I hit:** Homebrew's Maven brought in its own Java 27, so `java -version` showed 21 but `mvn -v` showed 27. I fixed it by setting `JAVA_HOME` in `~/.zshrc`. Lesson: build tools read `JAVA_HOME`, not whatever `java` is on your PATH.

### 0.3 Git and GitHub
- **What:** Created the repo with a `.gitignore` and README, made the first commit on `main`, and pushed to GitHub.
- **Why a `.gitignore` first:** It keeps build output (`target/`), IDE files and especially **secrets** (`.env`, AWS keys) out of git. Once a secret is pushed, assume it's leaked; deleting it later doesn't remove it from history.
- **Branching model:** `main` is always deployable. Every change goes on a `feature/...` branch and is merged through a pull request after review and CI.
- **Interview line:** *"We followed a feature-branch workflow: each story got its own branch and went through a PR with at least one review and a green CI build before merging to main."*

---

## Phase 1: Spring Boot REST basics

### 1.1 Service scaffold (issue #1)
- **What:** Generated `transaction-service` (Spring Boot 4.2, Java 21) with web MVC, validation, JPA, Postgres, Flyway and Actuator. Postgres 17 runs locally via `docker-compose.yml`.
- **Why Flyway owns the schema (`ddl-auto: validate`):** Schema changes become versioned SQL files that are reviewed in PRs and applied the same way in every environment. With `ddl-auto: update`, Hibernate silently alters production tables with no history or rollback. Hibernate only *validates* that the entities match.
- **Why env-var config (`${DB_URL:default}`):** One build artifact runs everywhere (laptop, Docker, Kubernetes + RDS); only the environment changes (the 12-factor app principle). Secrets never live in the code.
- **Why Docker for local Postgres:** Everyone gets the same DB version as production (RDS Postgres 17), with no local install, and it's disposable (`docker compose down -v`).
- **Things seen in the startup log:** HikariCP connection pool started → Flyway created `flyway_schema_history` (how it tracks which migrations ran) → Tomcat on 8080. `Ctrl+C` triggered a **graceful shutdown**: in-flight requests finish first, which matters for zero-downtime deploys on Kubernetes.
- **Interview line:** *"Schema changes went through Flyway migrations reviewed in PRs. Hibernate was set to validate-only, and all environment-specific config came from environment variables, so the same image ran in dev and prod."*
- **Review catch:** `@SpringBootTest` needs a live Postgres, so it passes locally but would fail in CI. Tracked as issue #3 (fix: Testcontainers).

### 1.2 Transactions table + JPA entity (issue #4)
- **What:** Flyway `V1__create_transactions.sql`, the `Transaction` entity, the `TransactionType`/`TransactionStatus` enums and a Spring Data `TransactionRepository`.
- **Why UUID ids (app-generated):** Not guessable, unique across services, and the id is known before insert (handy for the SQS message). Trade-off: larger than `BIGSERIAL`, and random inserts are a bit slower on the index.
- **Why `NUMERIC` / `BigDecimal` for money:** Floating point can't represent 0.1 exactly. Money must be exact.
- **Defence in depth:** Validation lives in Java *and* in DB constraints. The `UNIQUE(idempotency_key)` constraint is the only thing that stops two simultaneous duplicate requests (check-then-insert is a race condition).
- **Indexes:** `(status, created_at DESC)` and `(type, created_at DESC)` match the real list queries. Every index speeds up reads but slows writes, so add them for queries, not "just in case."
- **Entity design:** `@Enumerated(STRING)` (not ORDINAL, which breaks if the enum is reordered); no public setters, only a factory `received(...)` plus `markProcessed()` / `markFailed()`; `equals`/`hashCode` on the id.
- **Optimistic locking (`@Version`):** Hibernate runs `UPDATE ... WHERE id=? AND version=?`. If someone else updated first, 0 rows match → `OptimisticLockException` instead of silently overwriting (a "lost update"). Chosen over `SELECT ... FOR UPDATE` because conflicts are rare and it doesn't block readers.
- **Gotcha:** A `CHAR(3)` column vs a Java `String` fails `ddl-auto=validate` (Hibernate expects `VARCHAR`). Fixed with `@JdbcTypeCode(SqlTypes.CHAR)`.
- **Interview line:** *"I used optimistic locking with a version column for status updates, since concurrent writes to the same transaction were rare, and enforced idempotency with a unique constraint on the idempotency key so even concurrent duplicates couldn't create two rows."*

### 1.3 DTOs + input validation (issue #4)
- **What:** The `CreateTransactionRequest` and `TransactionResponse` records, Bean Validation annotations on fields, and a custom class-level `@ValidTransaction` for cross-field rules.
- **Why DTOs, not the entity, in the API:** The client can't set `id`/`status`/`version` (mass assignment), internal fields stay hidden, DB refactors don't break the public JSON, and there are no lazy-loading surprises during serialization.
- **Why records:** Immutable, with no boilerplate (constructor, getters, equals and toString are generated), which is a natural fit for data that is only carried, not changed.
- **Field vs cross-field rules:** `@NotNull`, `@Pattern`, `@Size` and `@Digits` handle single fields. Rules like "price required only for purchase orders" or "negative quantity only for adjustments" need a **class-level `ConstraintValidator`**, and it attaches each error to the specific field (`addPropertyNode`) so the client knows what to fix.
- **`Integer` not `int` in the request:** A missing JSON field becomes `null` → a clear "quantity is required" error. With `int` it would silently become `0`.
- **Interview line:** *"Requests were validated at the edge with Bean Validation, plus a custom class-level validator for type-specific business rules. Errors came back per field, and the API only exposed DTOs, never JPA entities."*

### 1.4 Controller, service, global error handling (issue #4)
- **What:** `TransactionController` (HTTP only) → `TransactionService` (`@Transactional` business logic) → `TransactionRepository`, plus a `@RestControllerAdvice` `GlobalExceptionHandler`.
- **Why layers:** Each layer has one job. The service has no HTTP in it, so the same logic can be called later from an SQS listener or a batch job, and it can be unit-tested with a mocked repository.
- **REST conventions:** POST → **201 Created** + `Location` header; GET → 200; `/api/v1/...` versioning so breaking changes go to `v2`.
- **Status codes:** **400** bad input (field errors listed), **404** unknown id, **409** conflict with existing data (unique constraint), **500** unexpected (logged with a stack trace; the client gets a generic message, never SQL or stack traces).
- **Why `ProblemDetail` (RFC 9457):** A standard JSON error shape (`type`, `title`, `status`, `detail` + extras like `errors[]`) that clients can parse the same way for every error. Extending `ResponseEntityExceptionHandler` gives the same format for Spring's built-in errors (missing header, malformed JSON, bad UUID).
- **Gotcha I hit:** Without a handler, a not-found and a duplicate key both came back as **500**, and the 400 had no field details. Default Spring error handling is not an API contract.
- **Review catches (PR #5):** (1) A typo in an enum (`"PURCHASE_ORDR"`) failed during JSON parsing, *before* `@Valid`, giving a vague "Failed to read request". Fixed by overriding `handleHttpMessageNotReadable` to report the field and the allowed values. (2) A SHIPMENT with a price was silently stored, which is misleading data. Fixed with a cross-field rule rejecting price/currency on non-PO types.
- **Two failure stages:** JSON → object (Jackson, `HttpMessageNotReadableException`) and then object → rules (`@Valid`, `MethodArgumentNotValidException`). Both now return the same `errors[]` shape.
- **Interview line:** *"All errors went through one @RestControllerAdvice that returned RFC 9457 Problem Details: 400 with per-field errors, 404, 409 for constraint conflicts, and a generic 500 that logged the stack trace server-side without leaking internals."*

### 1.5 Idempotent POST (issue #4)
- **Problem:** A client times out and retries, so without protection one purchase order gets created twice.
- **Design (same as Stripe):** The client sends an `Idempotency-Key` header. Same key + same body → return the original with **200** + `Idempotent-Replayed: true`. Same key + **different** body → **422** (a client bug). A new key → **201**.
- **Body comparison:** A SHA-256 hash of the canonical request fields is stored in `request_hash` (Flyway **V2**). BigDecimal is normalised so `12.5` and `12.50` match.
- **Race condition:** Two simultaneous requests can both pass "key not found?". The DB `UNIQUE` constraint lets exactly one INSERT win. The loser catches `DataIntegrityViolationException`, re-reads the winner's row and replays it.
- **Why `create()` is not `@Transactional`:** In PostgreSQL, a failed statement aborts the whole transaction, so the follow-up SELECT would also fail. Each repository call gets its own short transaction instead.
- **Migration pattern:** The new column is nullable. In production, use expand → backfill → contract (add nullable, fill old rows, then add NOT NULL later), so the deploy never locks or breaks existing rows.
- **Verified:** 10 concurrent identical POSTs → one 201, nine 200, **1 row** in the DB.
- **Interview line:** *"POSTs were idempotent via an Idempotency-Key header backed by a unique constraint. Retries got the original response, a reused key with a different payload got a 422, and concurrent duplicates were resolved by letting the constraint pick a winner and replaying it to the loser."*
