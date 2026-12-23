# PayCore

PayCore is a mini payment gateway, similar in idea to a small Razorpay or Stripe, built with Java 21 and Spring Boot.
Merchants will create orders through an API, customers will pay through a mock bank, money will move through a
double-entry ledger, and merchants will receive signed webhooks.

It is a learning project: it never handles real money or real card data.

## Status

Early development.

**Working today**
- Merchant sign-up, which issues an API key and stores only its hash
- API key authentication on every route except sign-up and the health check
- Orders: create and read, each merchant seeing only its own
- Paying an order through the mock bank: authorized, declined, or failed when the bank gives no answer
- Double-entry ledger model: accounts, append-only entries, and transactions that are refused unless debits equal
  credits (posting starts with capture)
- Interactive API docs (Swagger UI)
- A mock bank that approves, declines or hangs on request, and a bank client with strict timeouts
- One JSON shape for every API error
- A request id on every response and log line
- Health check

**Planned**
- Capture and refunds, posted to the ledger
- Idempotent requests
- Signed webhooks with retries

## Tech stack

- **In use:** Java 21, Spring Boot 3.5, Spring Security, PostgreSQL 16, Flyway, JUnit 5, Testcontainers, Docker Compose,
  springdoc-openapi
- **Planned:** Kafka, Redis, GitHub Actions, AWS

## Run it locally

You need Java 21, Maven and Docker.

```bash
docker compose up -d --wait
mvn -pl paycore-api spring-boot:run
```

The mock bank runs separately, on port 8090:

```bash
mvn -pl mock-bank spring-boot:run
```

Then, in another terminal:

```bash
curl localhost:8080/actuator/health
```

The defaults work with the bundled Postgres. To use another database, set `DATABASE_URL`, `DATABASE_USERNAME` and
`DATABASE_PASSWORD`. Set `SERVER_PORT` to change the port.

## API docs

With the app running, open <http://localhost:8080/swagger-ui.html> to browse and try every endpoint. Sign up first,
then click **Authorize** and paste your API key. The raw OpenAPI description is at `/v3/api-docs`.

## Sign up a merchant

```bash
curl -X POST localhost:8080/v1/merchants \
  -H 'Content-Type: application/json' \
  -d '{"name": "Asha Stores", "email": "asha@example.com"}'
```

The response contains the merchant's `apiKey`. It is shown only once, because PayCore stores just a SHA-256 hash of it.
Signing up again with the same email returns `409 EMAIL_ALREADY_REGISTERED`.

## Authenticate

Send the API key with every other request:

```bash
curl -X POST localhost:8080/v1/orders \
  -H 'Authorization: Bearer <your API key>' \
  -H 'Content-Type: application/json' \
  -d '{"amountPaise": 49900, "receipt": "rcpt-1"}'
```

A missing, unknown or revoked key gets `401 UNAUTHORIZED`.

## Orders

- `POST /v1/orders` creates an order and returns `201` with a `Location` header.
- `GET /v1/orders/{id}` reads it back. Another merchant's order returns `404 ORDER_NOT_FOUND`, exactly like a missing
  one, so its existence is never revealed.
- Amounts are whole paise (`49900` = ₹499.00). Decimals and quoted numbers are rejected, never rounded.
- Unknown fields are rejected too, so a field PayCore would ignore, such as `currency`, never goes unnoticed.
- `receipt` is your own optional reference, up to 64 characters, and must be unique among your orders.

## Payments

`POST /v1/orders/{orderId}/payments` pays an order with `{"method": "CARD"}` or `{"method": "UPI"}`. Add
`"simulate": "SUCCESS"`, `"DECLINE"` or `"TIMEOUT"` to choose what the mock bank does.

| Bank's answer | Response | Payment status |
|---|---|---|
| Approved | `201` | `AUTHORIZED` |
| Declined | `201` | `FAILED`, with `failureReason` |
| No usable answer within 5 seconds | `502 BANK_UNAVAILABLE` | `FAILED` with reason `BANK_UNAVAILABLE` |

- The amount always comes from the order, never from the payment request.
- An order can have only one payment that is in progress or succeeded. Paying again returns
  `409 PAYMENT_ALREADY_EXISTS`, unless every earlier payment failed. A database index enforces this, so it also holds
  when requests arrive at the same moment.
- No database transaction is open while the bank is deciding: the payment is saved first, the bank is asked, and its
  answer is saved in a second transaction.

## Mock bank

`mock-bank` stands in for a real card or UPI acquirer. `POST /authorizations` accepts an optional `simulate` field:

| `simulate` | What the bank does |
|---|---|
| `SUCCESS` | Approves, with a bank reference |
| `DECLINE` | Declines with `INSUFFICIENT_FUNDS` |
| `TIMEOUT` | Hangs for 10 seconds, then approves: the case where the caller cannot know the outcome |
| absent | Picks at random: 85% success, 10% decline, 5% timeout |

PayCore waits at most 2 seconds to connect and 5 seconds for an answer (`paycore.bank` in `application.yml`; set
`BANK_BASE_URL` to point elsewhere). Anything other than a clear approval or decline becomes `502 BANK_UNAVAILABLE`.

## Design decisions

Each important choice is written up as an architecture decision record (ADR): the context, the options considered,
and why one was chosen.

- [ADR-001: Store and compute amounts as whole paise in a 64-bit integer](docs/adr/ADR-001-amounts-as-bigint-paise.md)

## Run the tests

Docker must be running, because the integration tests start their own Postgres.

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
