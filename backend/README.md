# IELTS Graph – Backend

Spring Boot (Java 21+), PostgreSQL, Flyway. Source: `ielts-backend/ielts-backend/`.

## Requirements

- PostgreSQL running locally on port **5433** with an empty database **`ielts_graph`**.
  Flyway creates the schema and sample data (`src/main/resources/db/migration`) on startup.

## Database credentials

`application.yaml` reads the connection from environment variables. Nothing is committed:

| Variable | Required | Default |
|---|---|---|
| `DB_URL` | no | `jdbc:postgresql://localhost:5433/ielts_graph` |
| `DB_USERNAME` | yes | – |
| `DB_PASSWORD` | yes | – |
| `KG_NEO4J_URI` | no | `bolt://localhost:7687` |
| `KG_NEO4J_USERNAME` | no | `neo4j` |
| `KG_NEO4J_PASSWORD` | no | `NEO4J_PASSWORD`, the variable `docker-compose.yml` gives Neo4j, else `""` |
| `JWT_SECRET` | yes | – At least 32 bytes. Without it the app stops at startup |
| `JWT_ALLOW_RANDOM_SECRET` | no | `false`. `true` = random key when `JWT_SECRET` is empty, every token lost on restart (throwaway local runs; the tests turn it on) |
| `JWT_TTL` | no | `PT8H` (token lifetime) |
| `LOGIN_MAX_FAILURES` / `LOGIN_FAILURE_WINDOW` | no | `5` / `PT15M` (wrong passwords per username and IP) |
| `HTTP_BASIC_ENABLED` | no | `false`. The tests turn it on (`src/test/resources/config/application.yaml`) |

Without `DB_USERNAME` / `DB_PASSWORD` / `JWT_SECRET` the app stops at startup.

Set them in one of these ways:

- IntelliJ: *Run/Debug Configurations → Environment variables*: `DB_USERNAME=postgres;DB_PASSWORD=...`
- PowerShell: `$env:DB_USERNAME="postgres"; $env:DB_PASSWORD="..."; ./mvnw spring-boot:run`
- Git Bash: `DB_USERNAME=postgres DB_PASSWORD=... ./mvnw spring-boot:run`

## Run

```bash
cd ielts-backend/ielts-backend
DB_USERNAME=postgres DB_PASSWORD=... JWT_SECRET=<32+ random characters> ./mvnw spring-boot:run
```

- API: `http://localhost:8081/api` (port from `server.port`, override with `SERVER_PORT`)
- Swagger UI: `http://localhost:8081/swagger-ui.html`. To call protected endpoints, log in with `POST /api/auth/login`,
  then paste the `accessToken` into **Authorize**

## Test

```bash
DB_USERNAME=postgres DB_PASSWORD=... ./mvnw test
```

Tests use the same database. Most test classes run in a transaction that is rolled back;
the concurrency tests commit and clean up after themselves.

## Authentication

Login is by **username** and password. Email is required (contact address) but is not used to log in.

| Endpoint | Body | Result |
|---|---|---|
| `POST /api/auth/register` | `username, password, fullName, email, role (STUDENT\|TEACHER)` | Learner: token at once. Teacher: `PENDING`, no token until an admin approves (`POST /api/admin/teachers/{id}/approve`) |
| `POST /api/auth/login` | `username, password` | `{ accessToken, tokenType: "Bearer", expiresIn, user }`. 401 `ACCOUNT_PENDING` / `ACCOUNT_LOCKED`, 429 after too many wrong passwords |
| `PUT /api/users/me/password` | `currentPassword, newPassword` | New token; every older token stops working |

Send the token as `Authorization: Bearer <accessToken>`. The account is read on every request,
so locking it or changing its password applies at once. Logout is done by the app dropping the token.
Password rules: 8-72 characters with at least one letter and one digit.

```bash
curl -s -X POST localhost:8081/api/auth/login -H 'Content-Type: application/json'   -d '{"username":"student_enrolled","password":"Demo@123"}'
```

### Behind a reverse proxy

The wrong-password counter is keyed by username and client IP. Behind nginx or a load balancer every request
comes from the proxy's IP, so turn on Tomcat's `RemoteIpValve` and trust **only** your proxy:

```bash
SERVER_FORWARD_HEADERS_STRATEGY=native
SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES='10\.0\.0\.5'   # regex matching the proxy IP(s)
```

Do not use `framework`: Spring's `ForwardedHeaderFilter` trusts any `X-Forwarded-For`, which a client can forge.
Do not keep the default `internal-proxies` either: it trusts every private range (10.x, 172.16-31.x, 192.168.x),
so any machine on the same network could forge its IP.

### Known limits

- The wrong-password counter is in memory: it is reset by a restart and not shared between instances.
- It limits guesses per username and IP; one password tried on many usernames (password spraying) is not limited.
- The token lives 8 hours in the browser's `localStorage`, with no refresh token. An XSS could read it;
  changing the password, locking the account or an admin password reset revokes it at once (`token_version`).
- A request to a public endpoint with an expired token gets 401. The app drops the token on 401 and React Query
  retries once without it, so the page loads (about 1 s later).

## Demo accounts

Password for every account: `Demo@123`.

| Username | Role | Notes |
|---|---|---|
| `student_enrolled` | STUDENT | Enrolled in the Reading and Listening courses – use this one for the demo |
| `student_new` | STUDENT | No enrollment; used by tests |
| `teacher_demo` | TEACHER | Owns the sample courses |
| `teacher_other` | TEACHER | Owns nothing |
| `admin_demo` | ADMIN | |
