# CLAUDE.md

This file guides Claude Code (claude.ai/code) when it works in this repository. Read it in full before you change anything.

## Purpose of this service

`payment-service` is the **producer** microservice of a banking payments platform. It owns the **Payment** aggregate. Its job:

1. Receive payment orders through a REST API (`POST /payments`).
2. Validate them and persist them in its own database.
3. Publish domain events (`PaymentCreated`) to Kafka so that other services can react.

The platform is event-driven and split into separate repositories:

| Repository | Role |
|---|---|
| `payment-service` (this repo) | Producer. Owns payments, writes to its DB, publishes events. |
| Consumer services (separate repos, not created yet) | Subscribe to the topics and react (audit, notifications, ledger…). |

### Hard rules (never break these)

- **This repo does NOT consume Kafka events.** No `@KafkaListener`, no consumer business logic. Any consumer goes in its own repository.
- Kafka consumers are allowed **only in tests**, to check that an event reached the topic.
- This service does not call other microservices synchronously to do its job. It communicates through events.
- The event is published **only through the transactional outbox**. Never send to Kafka directly from the use case or the controller.
- If a request conflicts with these rules, stop and ask before you write code.

## Architecture: hexagonal + DDD

Dependencies always point inwards: `infrastructure → application → domain`. The domain does not depend on anything.

### Target package layout

Base package: `io.github.Samu7173.payment_service` (underscore because a hyphen is not valid in a Java package name).

```
domain/
  model/          Payment (aggregate root), PaymentStatus, value objects
  event/          PaymentCreated (domain event, record)
  port/out/       PaymentRepository, PaymentEventOutbox (output ports)
application/
  port/in/        CreatePaymentUseCase (input port)
  service/        CreatePaymentService (implements the use case)
infrastructure/
  persistence/    JPA adapter: entities, Spring Data repositories, mappers
  messaging/      Outbox relay + Kafka producer config + event message contract
  web/            PaymentsController, GlobalExceptionHandler, PaymentApiMapper
  config/         Bean wiring (PaymentServiceConfiguration), Kafka topic config
```

Rules per layer:

- **domain**: plain Java. No Spring, JPA, Jackson, Lombok or Kafka annotations or imports. Business invariants live in the aggregate, not in services or controllers.
- **application**: orchestrates use cases through the ports. No framework annotations except `@Transactional`. Use cases are plain classes registered as beans in `infrastructure/config` (no `@Service`).
- **infrastructure**: adapters only. It translates between the outside world and the domain. No business rules here.

### Current state vs target

The code does not match the target layout yet. Pending refactors, in order:

1. Move `domain/Payment` and `PaymentStatus` to `domain/model/`.
2. Add the input port `CreatePaymentUseCase` and move `service/CreatePaymentService` to `application/service/`.
3. Move `web/`, `mapper/` and `config/` under `infrastructure/`.
4. **Reconstituting the aggregate**: `PaymentRepositoryAdapter.toDomain` currently calls the `Payment` constructor (which generates a new id and timestamps) and then overwrites them with setters. Replace this with a static factory such as `Payment.restore(...)` that rebuilds an existing payment without generating values, and remove the public setters from the domain.

Do each refactor in its own small step. Run `./mvnw clean verify` after each step. Do not change behaviour while you move code.

## Functional scope

Only the **Create Payment** use case exists. Its functional spec is `docs/specifications/payment-creation.md` (scope, validation rules, acceptance criteria, open questions, and the `PaymentCreated` event contract in section 11). Read it before you change any behaviour. If something is not in the spec, ask; do not invent it.

`Payment` invariants (enforced in the constructor/factory): non-null account ids, `amount > 0`, scale ≤ 2, source ≠ destination, `description` ≤ 255 characters when present. A new payment gets a UUID, currency `EUR`, status `PENDING`, and `createdAt == updatedAt`. Validate in the domain even if OpenAPI already validates the request: the domain must never trust its callers.

Key points from the spec:

- Creating a payment creates an **order**, not a transfer. No balances, no execution, no account checks, no fraud detection, no auth in the MVP.
- The client never sends `id`, `currency`, `status`, `createdAt` or `updatedAt`.
- The payment must be persisted before the response is returned.
- Lifecycle: `PENDING → PROCESSING → COMPLETED | FAILED`, and `PENDING → CANCELLED`. Only creation in `PENDING` is in scope. When transitions are added, put them as methods on the aggregate (e.g. `payment.startProcessing()`) that reject invalid transitions, never as plain status setters.
- Timestamps are generated by the server with a consistent timezone representation.
- Section 14 lists **open questions** (account validation, execution, status transitions, other events, fraud, auth, multi-currency, external banks). Do not implement any of them unless I ask; they need a spec decision first.

## API-first (OpenAPI)

`docs/api/openapi.yaml` is the source of truth for the HTTP contract. During `generate-sources`, `openapi-generator-maven-plugin` (generator `spring`, `interfaceOnly`) generates:

- `...generated.api.PaymentsApi`: the interface that the controller implements.
- `...generated.model.*`: request/response DTOs (`CreatePaymentRequest`, `PaymentResponse`, `ErrorResponse`, generated `PaymentStatus`).

To change endpoints or DTOs, edit the YAML first and rebuild. Never hand-edit generated code (`target/generated-sources`). Generated DTOs never enter the domain: `PaymentApiMapper` (MapStruct, `componentModel = "spring"`) converts between them. Domain and OpenAPI enum values must match.

Contract details to keep in sync:

- `amount` is `number` / `format: bigdecimal`, `exclusiveMinimum: 0`, `multipleOf: 0.01`. Map it to `BigDecimal`, never `double`.
- `currency` enum has only `EUR`. `PaymentStatus` enum is `PENDING, PROCESSING, COMPLETED, FAILED, CANCELLED`. The domain `PaymentStatus` must have exactly the same values.
- `description` is optional, `maxLength: 255`.

The controller returns 201. Every error case in spec section 10 must return **400** with the same `ErrorResponse{code, message}` shape. That includes errors that never reach the domain: Bean Validation failures from the generated DTOs (`MethodArgumentNotValidException`), malformed JSON or an invalid UUID (`HttpMessageNotReadableException`). `GlobalExceptionHandler` currently maps domain `IllegalArgumentException` to `code: "INVALID_INPUT"`; check that it covers the other two and add tests if it doesn't.

## Persistence and event publishing (transactional outbox)

`CreatePaymentService.createPayment` is `@Transactional`. In one transaction it:

1. Saves the payment (`PaymentRepository` → `PaymentRepositoryAdapter` → JPA).
2. Appends `PaymentCreated` to the outbox (`PaymentEventOutbox` → `OutboxEventAdapter` → table `outbox_events`, `publishedAt` null until published).

Then, outside the request:

- `OutboxRelay` (`@Scheduled`) reads pending outbox rows, sends them to topic `payments.payment-created.v1` keyed by payment id, and marks them published. It stops at the first failure to keep order. Delivery is **at-least-once**, so consumers must be idempotent. It is single-instance only. Turn it off with `payments.outbox.relay.enabled=false`.
- `KafkaMessagingConfiguration` declares the topic (`NewTopic`, 3 partitions) and `@EnableScheduling`. Broker auto-create is off.
- `PaymentCreatedMessage` is the public JSON contract of the event: `eventId`, `eventType` (`PaymentCreated`), `eventVersion` (1), `occurredAt` (ISO-8601 with offset), `paymentId`, `sourceAccountId`, `destinationAccountId`, `amount` (string with exactly 2 decimals), `currency`, `description` (nullable), `status`. Consumers deduplicate by `eventId`, so it must be generated once, when the event is written to the outbox, and never regenerated on retry. Any breaking change needs a new `eventVersion` and a new topic (`.v2`). Update spec section 11 whenever the contract changes.
- Keys and values are plain strings. JSON uses Boot's Jackson 3 `JsonMapper` (`tools.jackson.*`).

## Tech stack

Spring Boot 4.1.1, Java 21, Maven, Spring Data JPA, PostgreSQL 17 (H2 locally), Spring for Apache Kafka (KRaft), MapStruct, Lombok (infrastructure only), OpenAPI Generator.

Lombok and MapStruct annotation processors are configured explicitly for both `compile` and `testCompile` in `pom.xml`. If you add another annotation processor, add it in both places.

## Commands

Use the Maven wrapper (`./mvnw` in Git Bash, `mvnw.cmd` in PowerShell):

```bash
./mvnw clean verify                                       # build + all tests (also regenerates OpenAPI code)
./mvnw test -Dtest=CreatePaymentServiceTest               # single test class
./mvnw test -Dtest=PaymentTest#methodName                 # single test method
./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # run against in-memory H2
./mvnw clean package && docker compose up --build         # app + Postgres 17 + pgAdmin + Kafka + Kafka UI
```

- `application.properties` sets no default profile, datasource or Kafka bootstrap servers. Use profile `local` (H2 in memory, console at `/h2-console`, `create-drop`, Kafka at `localhost:9094`; start it first with `docker compose up kafka`) or `docker` (Postgres at host `postgres`, credentials in `DB_USERNAME`/`DB_PASSWORD`, `ddl-auto=update`, Kafka at `kafka:9092`).
- Ports: app **8081**, pgAdmin 5050, Kafka 9094 (host listener; containers use `kafka:9092`), Kafka UI 8080.
- Kafka is a single KRaft node with no volume: `docker compose down` loses topics and messages (the app recreates the topic on start).
- The `Dockerfile` copies the jar already in `target/`, so run `./mvnw package` before you build the image.

## Tests

- Domain and application: plain JUnit + Mockito for the ports (`PaymentTest`, `CreatePaymentServiceTest`). No Spring context.
- Persistence: `@DataJpaTest` on H2 (`PaymentRepositoryAdapterTest` with `@Import(PaymentRepositoryAdapter.class)`; `OutboxEventAdapterTest` builds the adapter by hand with `JsonMapper.builder().build()` because the JPA slice has no `JsonMapper` bean).
- Messaging: `OutboxRelayTest`, plain JUnit with a mocked `KafkaTemplate`.
- Web: `PaymentsControllerTest`, `@SpringBootTest` + MockMvc, H2 datasource set with `@TestPropertySource` (no profile is active in tests).
- Every `@SpringBootTest` needs a broker: add `@EmbeddedKafka(partitions = 1, bootstrapServersProperty = "spring.kafka.bootstrap-servers")`. No Docker needed.
- `PaymentCreatedEventFlowTest` is the end-to-end test (POST → outbox → relay → topic). Its test consumer uses `consumer.subscribe(...)`, because `consumeFromAnEmbeddedTopic` only works with topics declared in `@EmbeddedKafka`. This test consumer is the only Kafka consumer allowed in this repo.
- Don't add `src/test/resources/application.properties`: it would hide the main one.
- Surefire only runs classes named `*Test`/`*Tests`. Don't use an `*IT` suffix.
- Spring Boot 4 moved the test autoconfigure packages, e.g. `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest` and `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`.

## How to work in this repo

- Before writing code for a new feature, check the spec and the OpenAPI contract. If either needs to change, update it first.
- Prefer small, reviewable changes. Tell me which files you will touch before large refactors.
- New use cases follow the same pattern: input port in `application/port/in`, plain service class in `application/service`, bean registered in `infrastructure/config`.
- New events: domain event record in `domain/event`, message contract in `infrastructure/messaging`, written through the outbox, documented in the spec.
- Every change must keep `./mvnw clean verify` green.