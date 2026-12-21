# Travel Mates Backend

Spring Boot 4.1 · Java 21 · Spring Data JPA · MySQL 8 · Spring Security (JWT — T-001/T-002) · hosted on Railway

## Run locally

1. Start MySQL (requires Docker Desktop):
   ```bash
   docker compose up -d
   ```
2. Run the app:
   ```bash
   ./mvnw spring-boot:run
   ```
   API is served at `http://localhost:8080/api/v1/...`

**IntelliJ IDEA:** open the `Backend/` folder (or `pom.xml`) as a project, set the Project SDK to Java 21, then run `OneTripApplication`.

## Tests

```bash
./mvnw test
```
Tests use an in-memory H2 database (`src/test/resources/application.properties`), so MySQL does not need to be running.

## Configuration

| Env var | Default (local) | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/onetrip` | JDBC URL |
| `DB_USERNAME` | `onetrip` | DB user |
| `DB_PASSWORD` | `onetrip` | DB password |
| `FRONTEND_URL` | `http://localhost:3000` | Allowed CORS origin (comma-separated for several) |
| `PORT` | `8080` | Set automatically by Railway |

On Railway, set `DB_URL` to `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}` and the user/password from the MySQL service variables.

## Conventions

- Package by feature: `com.onetrip.trip`, `com.onetrip.expense`, `com.onetrip.calendar`, `com.onetrip.media`, `com.onetrip.auth`
- All endpoints under `/api/v1`
- Money is stored as integer cents (`long` / `BIGINT`), never `double`

> `config/SecurityConfig.java` currently permits all requests so features can be built before auth exists. T-001 replaces it with the JWT filter chain.


### T-002: Login and stateless JWT authentication

Set `JWT_SECRET` to a Base64-encoded random key containing at least 32 bytes
(for example, generate one with `openssl rand -base64 32`). Supply it through
the environment; never commit it. The same key must be configured on every
backend instance and retained across restarts. Startup fails if it is missing
or too short. `JWT_TTL_SECONDS` defaults to `86400` (24 hours) and must be positive.

`POST /api/v1/auth/login` accepts `email`, `password`, and optional `inviteToken`.
A verified account with valid credentials receives HTTP 200 with `accessToken`,
`tokenType: "Bearer"`, `expiresInSeconds`, `expiresAt` (UTC ISO-8601), safe `user`
details, and `pendingInviteToken`. Headers `X-Token-Expires-At` and
`X-Token-Expires-In` mirror the body and are exposed through CORS.
The response uses `Cache-Control: no-store` and `Pragma: no-cache`.

Send `Authorization: Bearer <accessToken>` on each protected request. No server
session or refresh token is created. Missing, malformed, expired, or invalidly
signed tokens receive HTTP 401. Invalid login credentials receive HTTP 401;
valid credentials for an unverified account receive HTTP 403 with verification
guidance. Missing/blank required fields receive HTTP 400. Login does not change
verification status. The expanded US-001 verification endpoint is described below.

The frontend task T-003 handles browser persistence, expiry-driven re-login,
and navigation to the trip list or preserved invite target. The backend does
not redirect or accept invite membership during login.

Run backend tests with Java 21: `./mvnw test`. Tests use H2 and public test-only
signing material, and cover expiration with a fixed clock rather than sleeps.


### US-001 / FR-002: Complete email verification

The registration email opens the frontend at `/verify-email?token=...`.
After the user selects "Verify my email", it calls the public endpoint
`GET /api/v1/auth/verify?token=...`. A valid token returns HTTP 200 with a
confirmation message; missing, malformed, expired or already used tokens return
HTTP 400. Responses do not contain an access token or account details.

The backend hashes the supplied token, locks its stored row, checks expiry/use,
and marks the associated user VERIFIED and the token consumed in one transaction.
No schema change is required. Registration and verification tokens remain valid
for 24 hours; verification does not extend their lifetime.

The user then logs in with email/password through the existing login endpoint.
For a local Mailpit check, run both apps and SMTP on localhost:1025; open the
captured message at localhost:8025, follow its link, confirm verification, and log
in. With in-memory H2, restarting the backend removes accounts/tokens, so use a
new registration email after each restart. Resend/reset endpoints are not included.
