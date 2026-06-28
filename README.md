# Flash Sale & Payment Processing Platform

Spring Boot backend for a flash sale platform with inventory reservation, idempotent order/payment APIs, asynchronous Kafka payment processing, DLQ handling, and reservation expiry.

## Tech Stack

- Java 17+
- Spring Boot 3.3
- Spring Web, Validation, Spring Data JPA
- PostgreSQL
- Redis
- Kafka
- Flyway
- Swagger/OpenAPI
- JUnit 5 integration tests with H2

## Run Locally

Start infrastructure:

```bash
docker compose up -d
```

Run the application:

```bash
mvn spring-boot:run
```

Run tests:

```bash
mvn test
```

Swagger UI:

```text
http://localhost:8080/swagger-ui.html
```

## Run With Local MySQL

If Docker is not installed but MySQL is available, create the database/user first:

```sql
CREATE DATABASE flashsale;
CREATE USER 'flash'@'localhost' IDENTIFIED BY 'flash';
GRANT ALL PRIVILEGES ON flashsale.* TO 'flash'@'localhost';
FLUSH PRIVILEGES;
```

Then run from PowerShell:

```powershell
cd C:\Users\smart\Downloads\flash
$env:SPRING_PROFILES_ACTIVE="mysql"
$env:DB_HOST="localhost"
$env:DB_PORT="3306"
$env:DB_NAME="flashsale"
$env:DB_USER="flash"
$env:DB_PASSWORD="flash"
mvn spring-boot:run
```

The `mysql` profile disables Kafka and Redis by default so the application can start on a local machine with only MySQL installed. For the full asynchronous Kafka flow, use Docker Compose or provide Kafka and Redis separately.

## Environment

Copy `.env.example` values into your shell or IDE run configuration if needed. Defaults in `application.yml` already match `docker-compose.yml`.

Important variables:

- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`
- `REDIS_HOST`, `REDIS_PORT`
- `KAFKA_BOOTSTRAP_SERVERS`
- `APP_KAFKA_ENABLED`
- `APP_REDIS_ENABLED`
- `PAYMENT_SUCCESS_RATE`

## Architecture

```mermaid
flowchart LR
    Client[API Client / Postman] --> App[Spring Boot Application]
    App --> DB[(PostgreSQL)]
    App --> Redis[(Redis Idempotency Cache)]
    App --> Kafka[(Kafka)]
    Kafka --> PP[Payment Processor Module]
    PP --> Kafka
    Kafka --> Result[Payment Result Consumer]
    Result --> DB
    App --> Expiry[Reservation Expiry Scheduler]
    Expiry --> DB
    Kafka --> DLQ[Dead Letter Topic]
```

## Design Decisions

- Modular monolith: the payment processor is an internal module using Kafka topics. This keeps deployment simple for a take-home assignment while still showing event-driven boundaries.
- Inventory safety: order creation locks the product row with `PESSIMISTIC_WRITE`, reserves inventory before payment, and checks stock inside the same transaction.
- Idempotency: each idempotent API stores a payload hash and resulting resource ID in PostgreSQL. Reusing a key with the same payload returns the existing resource. Reusing a key with a different payload returns a conflict.
- Redis: Redis caches completed idempotency lookups, but PostgreSQL remains authoritative.
- Kafka processing: payment requests and results carry event IDs. Consumers store processed event IDs to ignore duplicate deliveries.
- Expiry: a scheduler expires unpaid reservations after 2 minutes and releases stock.
- DLQ: Kafka listener failures are retried and then routed to `payment.dlq`.

## API Summary

### Products

`POST /api/products`

```json
{
  "name": "iPhone 17",
  "price": 100000,
  "stock": 100,
  "saleStartTime": "2026-06-28T10:00:00",
  "saleEndTime": "2026-06-28T12:00:00"
}
```

`GET /api/products/{productId}`

### Orders

`POST /api/orders`

Header:

```text
Idempotency-Key: order-key-1
```

Body:

```json
{
  "userId": 101,
  "productId": 1,
  "quantity": 2
}
```

`GET /api/orders/{orderId}`

### Payments

`POST /api/payments`

Header:

```text
Idempotency-Key: payment-key-1
```

Body:

```json
{
  "orderId": "ORD-ABC123",
  "amount": 200000,
  "paymentMethod": "UPI",
  "forceStatus": "SUCCESS"
}
```

`forceStatus` is optional. Allowed values are `SUCCESS` and `FAILED`. If omitted, payment processing uses the configured random success rate.

`GET /api/payments/{paymentId}`

## Order Lifecycle

Supported order states:

- `PENDING`
- `PAYMENT_PENDING`
- `PAYMENT_SUCCESS`
- `PAYMENT_FAILED`
- `CONFIRMED`
- `FAILED`
- `EXPIRED`
- `REFUNDED`

Main transitions:

- Order created: stock reserved, order becomes `PENDING`.
- Payment initiated: order becomes `PAYMENT_PENDING`, `payment.requested` is published.
- Payment success: reserved stock is consumed, order becomes `CONFIRMED`.
- Payment failure: reserved stock is released, order becomes `PAYMENT_FAILED`.
- Expiry: reserved stock is released, order becomes `EXPIRED`.

## Test Coverage

The integration test suite covers:

- Successful order and payment flow.
- Payment failure and inventory release.
- Duplicate idempotent order request.
- Same idempotency key with different payload.
- 50 concurrent users attempting to buy 10 units, proving max 10 successful orders and no negative inventory.

## Postman

Import:

```text
postman/Flash Sale Platform.postman_collection.json
```

Use collection variables for `baseUrl`, `productId`, `orderId`, and `paymentId`.

## Assumptions and Tradeoffs

- PostgreSQL is the primary consistency boundary. Redis outage should not break correctness.
- The payment gateway is simulated by an internal processor module.
- The project uses Kafka retry plus DLQ. A full production outbox pattern is documented as a recommended extension but not implemented to keep the scope reasonable.
- Refund orchestration is represented by `REFUNDED` state when a late success arrives after an expired/failed order.
