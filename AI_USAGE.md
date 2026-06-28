# AI Usage Disclosure

AI tools were used for this assignment.

## Tools Used

- OpenAI Codex in the local workspace.

## Where AI Was Used

- Reading and summarizing the assignment PDF requirements.
- Generating the Spring Boot project structure.
- Implementing backend code for products, orders, payments, idempotency, inventory reservation, Kafka events, expiry handling, and tests.
- Drafting README, Docker Compose, `.env.example`, Postman collection, and setup instructions.

## Generated Code and Design Sections

- Domain model and persistence layer.
- REST controllers and DTOs.
- Idempotency handling.
- Inventory reservation and release logic.
- Payment processor simulation.
- Kafka publisher/listener and DLQ retry configuration.
- Integration tests for core flows.
- Documentation and setup files.

## Manually Reviewed Sections

- Business rules from the assignment were checked against the implementation.
- Concurrency strategy was reviewed around row-level product locking.
- Test coverage was verified with `mvn test`.

## Notes

The final code was validated locally. The database remains the source of truth for correctness; Redis is used only as a cache for faster idempotency lookups.
