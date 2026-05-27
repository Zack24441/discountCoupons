# Discount Coupons Service

A REST service for managing discount coupons: create coupons and register their usage. Built to
behave correctly in a concurrent, multi-instance production environment.

## Features

- **Create a coupon** — unique code, creation date, max uses, current uses, target country.
- **Redeem a coupon** — atomically claims one use, first-come-first-served.
- **Case-insensitive codes** — `WIOSNA` and `wiosna` are the same coupon.
- **Country restriction** — a coupon can be limited to one country, enforced by the caller's IP
  via a geolocation lookup.
- **One redemption per user** (the optional requirement) — a request carries a user id; each user
  can redeem a given coupon only once.
- **Distinct, machine-readable failures** — unknown code, disallowed country, exhausted coupon, and
  already-redeemed each return a specific HTTP status and error code.
- **Interactive API docs** — Swagger UI at `/swagger-ui`, from an OpenAPI spec generated at compile
  time (no runtime overhead).

## Tech stack

| Concern            | Choice                                                              |
|--------------------|---------------------------------------------------------------------|
| Language / runtime | Java 21, Micronaut 4.10 (Netty)                                     |
| Persistence        | PostgreSQL via Micronaut Data JDBC + HikariCP                       |
| Schema migrations  | Flyway                                                              |
| DTO ↔ domain       | MapStruct                                                          |
| Geolocation        | Local DB-IP Lite (MaxMind format, in-process) → cached ip-api.com fallback |
| Build              | Gradle (Kotlin DSL)                                                 |
| API docs           | OpenAPI 3 (compile-time `micronaut-openapi`) + Swagger UI           |
| Unit tests         | JUnit 5 + Mockito                                                   |
| Integration tests  | REST Assured + Testcontainers (auto-managed by Micronaut Test Resources) |

## Requirements

- JDK 21
- Docker (for tests / `./gradlew run`, which auto-provision PostgreSQL, and for `docker compose`)

## Running

### Locally — zero setup (recommended)

```bash
./gradlew run
```

Micronaut Test Resources starts a throwaway PostgreSQL container and Flyway applies the schema. The
API is then available on `http://localhost:8080`.

### Tests

```bash
./gradlew test      # unit + integration (a PostgreSQL container is started automatically)
```

### Production-like, fully containerized

```bash
./gradlew shadowJar
docker compose up --build
```

The packaged JAR (no Test Resources) reads its datasource from the env vars wired in
`docker-compose.yml`. In a real deployment provide `DATASOURCES_DEFAULT_URL`,
`DATASOURCES_DEFAULT_USERNAME`, `DATASOURCES_DEFAULT_PASSWORD`.

## API docs (Swagger UI)

With the app running, open **`http://localhost:8080/swagger-ui`** to explore and call every endpoint
from the browser. The OpenAPI spec is generated at compile time by `micronaut-openapi` (driven by
`openapi.properties`) and served at `/swagger/discount-coupons-api-0.1.yml`; the UI assets are bundled
locally, so it works offline.

> Tip: to test the country restriction from Swagger UI, add an `X-Forwarded-For` header with a public
> IP from the coupon's country on the redeem request.

## API

Base path: `/api/coupons`.

### Input constraints

| Field      | Rules                                                            |
|------------|------------------------------------------------------------------|
| `code`     | 3–64 chars; letters, digits, `-`, `_` (case-insensitive, unique) |
| `country`  | ISO 3166-1 alpha-2 (two letters)                                 |
| `maxUses`  | positive integer                                                 |
| `userId`   | ≤128 chars; letters, digits, `-` `_` `.` `@`                     |

These constraints are encoded in the OpenAPI schema, so Swagger UI surfaces and enforces them.
Violations return `400` with code `VALIDATION_ERROR`.

### Create a coupon — `POST /api/coupons`

```bash
curl -i -X POST localhost:8080/api/coupons \
  -H 'Content-Type: application/json' \
  -d '{"code":"WIOSNA","country":"PL","maxUses":2}'
```

`201 Created`

```json
{"id":1,"code":"WIOSNA","country":"PL","maxUses":2,"currentUses":0,"createdAt":"2026-05-27T18:00:00Z"}
```

`409 Conflict` with code `DUPLICATE_COUPON_CODE` if the code already exists (case-insensitive);
`400 Bad Request` with code `VALIDATION_ERROR` for invalid input.

### Read a coupon — `GET /api/coupons/{code}`

```bash
curl localhost:8080/api/coupons/wiosna      # case-insensitive
```

### Redeem a coupon — `POST /api/coupons/{code}/redemptions`

```bash
curl -i -X POST localhost:8080/api/coupons/wiosna/redemptions \
  -H 'Content-Type: application/json' \
  -H 'X-Forwarded-For: 188.146.0.1' \
  -d '{"userId":"user-1"}'
```

`201 Created`

```json
{"couponCode":"WIOSNA","userId":"user-1","redeemedAt":"2026-05-27T18:01:00Z","currentUses":1,"maxUses":2,"remainingUses":1}
```

The caller's IP is taken from the configured forwarded header (`X-Forwarded-For` by default),
falling back to the socket address.

### Redemption outcomes

| Situation                              | HTTP | Error code              |
|----------------------------------------|------|-------------------------|
| Success                                | 201  | —                       |
| Code does not exist                    | 404  | `COUPON_NOT_FOUND`      |
| Caller's country not allowed / unknown | 403  | `COUNTRY_NOT_ALLOWED`   |
| Coupon already at max uses             | 409  | `COUPON_EXHAUSTED`      |
| User already redeemed this coupon      | 409  | `ALREADY_REDEEMED`      |
| Invalid request body                   | 400  | `VALIDATION_ERROR`      |

Errors share one body shape: `{"code":"...","message":"..."}`.

## Data model

```
coupon(id, code [unique, upper-cased], country, max_uses, current_uses, created_at)
coupon_redemption(id, coupon_id → coupon, user_id, redeemed_at)   unique(coupon_id, user_id)
```

See `src/main/resources/db/migration/V1__init_coupon_schema.sql`.

## Design decisions

- **First-come-first-served under concurrency.** A use is claimed with a single atomic statement,
  `UPDATE coupon SET current_uses = current_uses + 1 WHERE id = ? AND current_uses < max_uses`. The
  database evaluates the guard under a row lock against the latest committed value, so concurrent
  callers can never exceed `max_uses` and there are no lost updates — with no application-level
  locking and correct behaviour across multiple service instances. `0` rows updated means the
  coupon is exhausted. READ COMMITTED isolation is sufficient. *(Alternatives: optimistic locking
  with `@Version` needs a retry loop; `SELECT … FOR UPDATE` serializes more than necessary.)*
- **Case-insensitive uniqueness.** Codes are normalised to upper-case on every write and lookup,
  backed by a `UNIQUE` constraint. *(Alternative: a `UNIQUE INDEX ON coupon(upper(code))` while
  preserving original casing.)*
- **One redemption per user.** Enforced by a `UNIQUE(coupon_id, user_id)` constraint. A cheap
  existence check gives a friendly response; the constraint is the race-safe backstop (a concurrent
  duplicate that slips past the check surfaces as SQLSTATE `23505` and is mapped to
  `ALREADY_REDEEMED`). Redemption is inserted *before* the counter is incremented, all in one
  transaction, so a caller that loses the race for the last use is fully rolled back — no orphaned
  redemption, no consumed-and-released slot.
- **Geolocation: local-first, remote fallback.** `GeoLocationService` is the abstraction; the
  `@Primary` implementation resolves the country from a **bundled DB-IP Lite database in-process**
  (no network — removing the per-request latency, rate limit and availability dependency of a remote
  API), and only falls back to **ip-api.com** for IPs the local database doesn't know. The fallback
  caches successful lookups (Caffeine, TTL + bounded size; failures aren't cached) to minimise remote
  calls (TTL + bounded size; failures aren't cached), with a short connect/read timeout and one
  retry so a slow third party can't stall a request. Any failure degrades to "country unknown";
  whether that rejects a country-restricted coupon is configurable (`geo.reject-when-country-unknown`,
  default `true`). The country is resolved in the web adapter and passed into the service, so the
  geolocation lookup never happens while a database transaction/connection is held. The abstraction
  keeps the country rules trivially testable by mocking, and makes swapping in an edge-provided
  country header (e.g. Cloudflare `CF-IPCountry`) a one-class change.
- **Typed, exhaustive error mapping.** Domain failures are a `sealed` exception hierarchy; the HTTP
  mapping is an exhaustive `switch`, so adding a failure type without mapping it is a compile error.
- **Off the event loop.** Controller handlers run on the blocking executor
  (`@ExecuteOn(TaskExecutors.BLOCKING)`) because they do blocking JDBC, keeping Netty responsive.
- **Immutable domain.** `Coupon`/`CouponRedemption` are records; the usage counter only ever changes
  through the atomic SQL above, never by mutating an in-memory object.

## Project structure

```
com.example.coupon
├── api          controllers, DTOs, MapStruct mapper, HTTP exception handlers
├── domain       Coupon/CouponRedemption entities, CouponService, sealed exceptions
├── repository   Micronaut Data JDBC repositories
└── geo          GeoLocationService: local DB-IP lookup (primary) + cached ip-api fallback + client-IP resolution
```

## Attributions

IP geolocation uses the **IP to Country Lite** database by [DB-IP](https://db-ip.com), licensed under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The database file is bundled (gzipped) at
`src/main/resources/geoip/`. To refresh it, download the latest `dbip-country-lite-YYYY-MM.mmdb.gz`
from db-ip.com and replace the file (a `.mmdb` works too — the loader handles both via
`geo.mmdb.resource-path`).

## Tests

- **`CouponServiceTest`** — unit tests (Mockito) covering every branch of create and redeem,
  including case-insensitivity, the country rules, exhaustion, and the duplicate/already-redeemed
  races.
- **`CouponApiIntegrationTest`** — full HTTP path against real PostgreSQL; only the geo provider is
  mocked.
- **`CouponConcurrencyIntegrationTest`** — fires 200 concurrent redemptions at a coupon with
  `maxUses = 50` and asserts exactly 50 succeed, the rest are rejected as exhausted, and the
  persisted counter equals the cap.
