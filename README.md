# PayCore

PayCore is a mini payment gateway, similar in idea to a small Razorpay or Stripe, built with Java 21 and Spring Boot.
Merchants will create orders through an API, customers will pay through a mock bank, money will move through a
double-entry ledger, and merchants will receive signed webhooks.

It is a learning project: it never handles real money or real card data.

## Status

Early development.

**Working today**
- One JSON shape for every API error
- A request id on every response and log line
- Health check

**Planned**
- Merchants and API key authentication
- Orders, payments and refunds
- Double-entry ledger
- Idempotent requests
- Signed webhooks with retries

## Tech stack

- **In use:** Java 21, Spring Boot 3.5, Spring Security, PostgreSQL 16, Flyway, JUnit 5, Docker Compose
- **Planned:** Kafka, Redis, Testcontainers, GitHub Actions, AWS

## Run it locally

You need Java 21, Maven and Docker.

```bash
docker compose up -d --wait
mvn -pl paycore-api spring-boot:run
```

Then, in another terminal:

```bash
curl localhost:8080/actuator/health
```

The defaults work with the bundled Postgres. To use another database, set `DATABASE_URL`, `DATABASE_USERNAME` and
`DATABASE_PASSWORD`. Set `SERVER_PORT` to change the port.

## Run the tests

```bash
mvn test
```

## Errors

Every error handled by the API has the same shape:

```json
{
  "code": "ROUTE_NOT_FOUND",
  "message": "No such route",
  "requestId": "6f1c2a52-0d7e-4c55-9a3c-3f0e0c1b7a11",
  "timestamp": "2026-01-01T10:00:00Z",
  "details": []
}
```

- `code` is stable, so client code can rely on it. `message` is for people and may change.
- `details` lists the invalid fields when validation fails.
- `requestId` is also sent in the `X-Request-Id` response header. Clients can send their own id in that header, using
  up to 64 letters, digits, `-` or `_`.
