# OTP Jenereta

[![Build](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/build.yml/badge.svg)](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/build.yml)
[![Lint](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/lint.yml/badge.svg)](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/lint.yml)
[![Release](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/release.yml/badge.svg)](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/release.yml)
[![Test](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/test.yml/badge.svg)](https://github.com/SanctumLabs/otp-jenerata/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/sanctumlabs/otp-jenerata)](https://github.com/sanctumlabs/otp-jenerata/blob/main/.github/LICENSE)
[![Version](https://img.shields.io/github/v/release/sanctumlabs/otp-jenereta?color=%235351FB&label=version)](https://github.com/sanctumlabs/otp-jenerata/releases)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/084c8c187fb3410bbf8987e3e99e5922)](https://app.codacy.com/gh/SanctumLabs/otp-jenerata/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)
[![Kotlin Version](https://img.shields.io/badge/Kotlin-2.4.21-blue.svg)](https://kotlinlang.org)

Backend API service that issues one-time passwords (OTPs) for a user ID and verifies them.

A calling service asks for a code for a user, delivers it to the user itself (SMS, email, ...), then sends back what the
user typed to be verified. This service does not deliver codes. Codes are stored in PostgreSQL.

## How it works

- **Generate**: `POST /api/v1/otp` creates a code for the user with the configured generator (time-based TOTP by
  default), stores it, and returns it with its expiry time.
- **Verify**: `POST /api/v1/otp/verify` checks a code against the user's **latest** code only. A code verifies at most
  once. Codes are compared in constant time. Verification fails if the code is wrong, already used, locked or expired.
- **Attempt limit**: each wrong guess counts against the user's latest code. After `verification.maxAttempts` wrong
  guesses (3 by default) that code is locked; request a new one.
- **Rate limit**: both endpoints are limited per `userId` (5 requests per 60 seconds by default); excess requests get
  `429 Too Many Requests`. Counters are kept in memory, per instance.
- **Authentication**: both endpoints require a JWT bearer token (see [Authentication](#authentication)). `/health` is
  open.

## API

### `POST /api/v1/otp`

```json
{ "userId": "alice" }
```

`201 Created`:

```json
{ "userId": "alice", "code": "173262", "expiryTime": "2026-12-24T22:25:09" }
```

### `POST /api/v1/otp/verify`

```json
{ "userId": "alice", "code": "173262" }
```

`200 OK`:

```json
{ "userId": "alice", "code": "173262", "status": "VERIFIED" }
```

`status` is one of:

| status                | meaning                                                                            |
|-----------------------|------------------------------------------------------------------------------------|
| `VERIFIED`            | the code was the user's latest, unused, unexpired code; it is now used             |
| `FAILED_VERIFICATION` | wrong code, already used, locked after too many attempts, or no code for this user |
| `CODE_EXPIRED`        | the code matched but has expired                                                   |

Other responses: `401` (missing or invalid JWT), `429` (rate limit), `500` with `{"message": ...}` on unexpected
errors.

### Other endpoints

- `GET /health`: returns `Healthy`. No authentication.
- `GET /metrics-micrometer`: Prometheus metrics.

## Authentication

Callers send `Authorization: Bearer <token>`. The token must be HMAC256-signed with `jwt.secret`, with issuer
`jwt.domain` and audience `jwt.audience`.

**Set `JWT_SECRET` in every deployment.** The default in `application.conf` is only for local development.

**Set `GENERATOR_KEY` in every deployment too**, to a long random value kept secret. The TOTP and Google
generators derive a code from this key, the user ID and the time, so anyone who knows the key can compute a user's
current code. The default is checked in.

## Configuration

Settings live in [`app/src/main/resources/application.conf`](app/src/main/resources/application.conf). Each one can be
overridden with an environment variable:

| environment variable | default | purpose |
|---|---|---|
| `PORT` | `8080` | HTTP port |
| `JWT_SECRET`, `JWT_DOMAIN`, `JWT_AUDIENCE`, `JWT_REALM` | dev values | JWT verification |
| `GENERATOR_KEY` | dev value | server key the codes are derived from; **must be set** |
| `TBOTP_GENERATOR_KEY`, `HBOTP_GENERATOR_KEY`, `GBOTP_GENERATOR_KEY` | `GENERATOR_KEY` | per-generator key |
| `GENERATOR_HMAC_ALGORITHM` | `SHA1` | `SHA1`, `SHA256` or `SHA512` |
| `TBOTP_ENABLED` | `true` | use the time-based generator (TOTP) |
| `TBOTP_CODE_DIGITS`, `TBOTP_TIME_STEP`, `TBOTP_TIME_STEP_UNIT` | `6`, `5`, `MINUTES` | TOTP code length and lifetime |
| `HBOTP_ENABLED`, `HBOTP_CODE_DIGITS` | `false`, `6` | HMAC-based generator (HOTP); 30 s lifetime |
| `GBOTP_ENABLED` | `false` | Google Authenticator-style generator; 30 s lifetime |
| `OTP_MAX_ATTEMPTS` | `3` | wrong guesses before a code is locked |
| `OTP_RATE_LIMIT`, `OTP_RATE_LIMIT_PERIOD_SECONDS` | `5`, `60` | requests per user per period |
| `DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `DATABASE_URL` | local compose database | PostgreSQL connection |

Only one generator is used. TOTP takes precedence when enabled, so set `TBOTP_ENABLED=false` to use HOTP or the Google
generator.

## Getting started

Prerequisites:

1. JDK 17 or newer to run Gradle (the wrapper is Gradle 9; the bytecode targets Java 11). Use `./gradlew`.
2. [Docker](https://www.docker.com/), for the local database and the integration tests (Testcontainers).

Run the service against a local PostgreSQL:

```bash
docker compose up -d
./gradlew :app:run
```

It listens on port 8080. The schema is created (and missing columns added) on startup.

## Running tests

```bash
./gradlew unittests          # unit tests, no Docker needed
./gradlew integrationtests   # integration tests, needs Docker (Testcontainers)
docker compose up -d
./gradlew e2e                # end-to-end tests, need the compose database
./gradlew detekt             # lint
```

`./gradlew test` runs all three. `./gradlew jacocoTestReport` writes a coverage report.

## Docker image

```bash
docker build -t otp-jenerata .
```

The image builds with the Gradle wrapper on JDK 17 and runs on a JRE 17 image as a non-root user.

## Architecture

Gradle multi-module project in a clean-architecture layout. See [docs/Architecture.md](./docs/Architecture.md) and
[AGENTS.md](./AGENTS.md).

- `app/core`: entities, ports, use-case interfaces
- `app/domain`: use cases and code generators
- `app/datastore`: PostgreSQL storage (Exposed, HikariCP)
- `app/api`: HTTP routes and DTOs
- `app`: the runnable Ktor application (plugins, DI, configuration)

## Built With

1. [Kotlin](https://kotlinlang.org) - Source language
2. [Ktor](https://ktor.io/) - Web framework
3. [Exposed](https://github.com/JetBrains/Exposed) and [PostgreSQL](https://www.postgresql.org/) - Storage
4. [Koin](https://insert-koin.io/) - Dependency injection
5. [kotlin-onetimepassword](https://github.com/marcelkliemannel/kotlin-onetimepassword) - OTP algorithms
6. [Gradle](https://gradle.org) - Build tool
7. [Detekt](https://detekt.dev/) - Static analysis
8. [JUnit 5](https://junit.org/junit5/), [MockK](https://mockk.io/) and [Testcontainers](https://testcontainers.com/) -
   Tests
9. [JaCoCo](https://www.jacoco.org/jacoco/) - Test coverage
