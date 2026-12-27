# Tomato Delivery Backend

Backend for a food delivery service: orders, payments, rider dispatch and live order tracking.

## Tech stack

Java 21, Spring Boot, Spring Security (JWT), Spring Data JPA / Hibernate, MariaDB or MySQL, Maven, Swagger (springdoc-openapi)

## Status

| Feature | Status |
|---|---|
| Registration, login, roles (JWT) | Done |
| Order state machine, idempotent order creation | Done |
| Signed, idempotent payment webhook | Done |
| Rider location updates | Done |
| Dispatch with 30-second offers | Done |
| Live tracking (SSE) with ETA | Done |
| OpenAPI docs at `/docs` | Done |
| Test hooks (`/api/eval/actors`) | Pending |
| AI support (`/api/support/ask`) | Pending |
| Race condition tests and simulator | Pending |

## Run locally

You need JDK 21 and MariaDB (or MySQL) running on port 3306.

Set these environment variables:

| Variable | Required | Description |
|---|---|---|
| `DB_PASSWORD` | Yes | Database `root` password |
| `JWT_SECRET` | Yes | Random text, at least 32 characters |
| `PAYMENT_WEBHOOK_SECRET` | No | Defaults to the test secret `whsec_aiopen_r2_test` |
| `DB_DIALECT` | MySQL only | `org.hibernate.dialect.MySQLDialect` |
| `PORT` | No | Defaults to `8080` |

Then start the app (Windows PowerShell):

```powershell
$env:DB_PASSWORD="your-password"
$env:JWT_SECRET="replace-with-a-long-random-secret-value"
.\mvnw.cmd spring-boot:run
```

On Mac or Linux, use `export` and `./mvnw spring-boot:run`.

Open `http://localhost:8080/docs`.

## API

| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/register` | Anyone |
| POST | `/api/auth/login` | Anyone |
| POST | `/api/orders` (needs `Idempotency-Key`) | Customer |
| GET | `/api/orders/{id}` | People linked to the order, admin |
| POST | `/api/orders/{id}/status` | Depends on the change |
| GET | `/api/orders/{id}/track` | Customer who placed it |
| POST | `/api/riders/{id}/location` | That rider |
| GET | `/api/riders/{id}/offers` | That rider |
| POST | `/api/riders/{id}/offers/{offerId}/accept` | That rider |
| POST | `/api/payments/webhook` | Payment provider (signed) |

Send the login token as `Authorization: Bearer <token>`.

## Order flow

`PLACED → ACCEPTED → READY → PICKED_UP → DELIVERED`

- The restaurant moves an order to `ACCEPTED` (only after payment) and `READY`.
- The assigned rider moves it to `PICKED_UP` and `DELIVERED`.
- Cancellation: customer while `PLACED`; restaurant while `PLACED` or `ACCEPTED`; admin any time before `PICKED_UP`.

## Dispatch

- A background job checks every second for `READY` orders without a rider.
- It offers each one to the nearest rider within 5 km who was seen in the last 60 seconds and has spare capacity.
- An offer lasts 30 seconds.
- Database row locks stop two riders getting the same order.

## Live tracking

Server-Sent Events, pushed every 2 seconds:

```bash
curl -N -H "Authorization: Bearer <token>" http://localhost:8080/api/orders/1/track
```

```
event:update
data:{"status":"PICKED_UP","riderLat":18.63,"riderLng":73.80,"etaMinutes":5}
```

The ETA is an estimate based on straight-line distance at 25 km/h.

## Payment webhook

Header: `X-Signature: t=<unix seconds>,v1=<hex HMAC-SHA256(secret, "<t>.<raw body>")>`

```json
{"id": "evt_1", "type": "payment.succeeded", "data": {"order_id": 1, "amount": 250}}
```

## Known limitations

- A restaurant's location has to be set directly in the database.
- The order total comes from the request, and `restaurantId` is not checked on creation.
- Admin accounts cannot be created through the API.
- Rider locations are stored in the database, not Redis.
