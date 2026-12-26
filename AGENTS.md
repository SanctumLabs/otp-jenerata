# AGENTS.md

## What this is

`otp-jenerata` is a Kotlin/Ktor HTTP service that issues one-time passwords
for a user ID and verifies them. Codes are stored in PostgreSQL. A caller asks
for a code (`POST /api/v1/otp`), delivers it to the user itself, then checks
what the user typed (`POST /api/v1/otp/verify`).

## Layout

Gradle multi-module build, clean-architecture style (see
`docs/Architecture.md`):

- `app/core`: entities (`OtpCode`, `UserId`, statuses), ports
  (`OtpDataStore`), use-case interfaces. No frameworks.
- `app/domain`: use cases (`CreateOtpServiceImpl`, `VerifyOtpServiceImpl`)
  and the code generator (`RandomOtpCodeGenerator`: random digits from
  `SecureRandom`).
- `app/datastore`: Exposed + HikariCP implementation of `OtpDataStore`
  (table `otps`).
- `app/api`: Ktor routes and DTOs (`/api/v1/otp`, `/api/v1/otp/verify`).
- `app`: the runnable application: Ktor plugins, Koin wiring,
  `application.conf`.
- `libs/testfixtures`: Testcontainers PostgreSQL fixtures shared by tests.
- `buildSrc`: dependency and plugin versions (`Dependencies.kt`,
  `Plugins.kt`, `Versions.kt`).
- Config: `app/src/main/resources/application.conf` (each setting can be
  overridden by an env var named there).

## Setup

- JDK 17 or newer to run Gradle (the wrapper is Gradle 9; bytecode targets
  Java 11). Use `./gradlew`.
- Docker, for integration tests (Testcontainers) and for the local database.

## Commands

```bash
./gradlew dependencies          # resolve dependencies
./gradlew build -x test -x detekt -x detektMain   # compile and package
./gradlew detekt                # lint: conf/linting/detekt/detekt.yml
./gradlew unittests             # @Tag("unit"), no Docker needed
./gradlew integrationtests      # @Tag("integration"), needs Docker
docker compose up -d            # local Postgres on :5432
./gradlew e2e                   # @Tag("e2e"), needs the compose Postgres
./gradlew :app:run              # serves on :8080 (GET /health)
```

Try it:

```bash
# the OTP routes need a JWT signed with jwt.secret (see README.md)
curl -XPOST localhost:8080/api/v1/otp -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"userId":"alice"}'
curl -XPOST localhost:8080/api/v1/otp/verify \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"userId":"alice","code":"<code>"}'
```

Tag every test class with `unit`, `integration` or `e2e`; the test tasks
select by tag. Running `assemble` or `clean` installs the git hooks in
`scripts/githooks`. They run `./gradlew detekt` before a commit and
`./gradlew test -x e2e` before a push (the `test` task runs all three tags,
so it needs Docker and the compose database).

## Conventions

- Conventional commits, lower-case subject: `type(scope): subject`, with
  types build, ci, chore, docs, feat, fix, perf, refactor, style, test
  (`scripts/githooks/prepare-commit-msg.sh`). semantic-release
  (`.releaserc`) versions releases from `main` (prereleases from
  `develop`).
- Work on a branch and open a pull request into `main`.

## Known gaps

- There are no schema migrations. On startup `DatabaseFactory` creates
  missing tables and columns and drops the old unique constraint on
  `code`; any other change needs code there.
