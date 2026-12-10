# Supply Chain Transaction Platform

Backend services for a supply chain platform: REST APIs that validate and route transactions (purchase orders, shipments and inventory adjustments) to upstream sources, with asynchronous processing on AWS SQS + Lambda.

## Tech stack
Java 21 · Spring Boot 3 · Maven · PostgreSQL (Amazon RDS) · AWS SQS, Lambda, DynamoDB · Docker · Kubernetes · JUnit 5 · Mockito · JaCoCo · OpenAPI/Swagger · GitHub Actions

## Architecture
```
Client ──REST──► transaction-service (Spring Boot)
                   │ validate → route to upstream (Supplier / Carrier / Warehouse)
                   │ save to PostgreSQL (status = RECEIVED)
                   └─► SQS: transactions-queue ──► Lambda: transaction-processor
                          │ (3 retries)                │ idempotency check (DynamoDB)
                          └─► transactions-dlq         │ update status (PROCESSED / FAILED)
```

## Status
🚧 In progress. See [docs/LEARNING.md](docs/LEARNING.md) for the build log and design decisions.
