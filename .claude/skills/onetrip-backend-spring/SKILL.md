---
name: onetrip-backend-spring
description: "Use when writing or reviewing Travel Mates backend code under Backend/: Spring Boot controllers, services, JPA entities, repositories, DTOs, JWT/security, membership authorization, error envelope, MySQL persistence, integer-cents money, email/media adapters, and JUnit/MockMvc tests."
---

# Travel Mates backend conventions (Java 21, Spring Boot, MySQL)

Source of truth: `specs/contracts/interfaces.md`, `specs/contracts/domain.md`, `.github/copilot-instructions.md` section 3, 5, 6, 9.

## Layout (`Backend/src/main/java/com/onetrip/`)
`controller/` HTTP only; `service/` use cases, transactions, rules; `repository/` Spring Data; `model/` JPA entities; `dto/` immutable records with Jakarta Validation; `config/` and `security/` JWT, SecurityConfig, `WorkspaceSecurityService`, `MembershipAuthorization`; `exception/` mapped errors; `util/`.
Constructor injection; records for DTOs; REST under `/api/v1`.

## Rules
- **Auth:** stateless JWT, 24 h, `Authorization: Bearer <JWT>`, validated on every protected request. BCrypt cost >= 10. 401 missing/invalid credentials, 403 non-member or insufficient role, 404 missing resource per contract.
- **Tenant isolation:** every trip-scoped read/write checks active membership before touching data. Organizer-only: trip metadata, invites, member removal. Organizer cannot remove themselves.
- **Errors:** JSON envelope `{timestamp,status,error,message,path}`; no stack traces, SQL, tokens or secrets.
- **Money:** `long` integer cents / `BIGINT`; never `double`/`float`. Equal split across all active members; remainder cents to the payer; every balance response sums to 0, otherwise return an explicit server error. Idempotency key on expense creation.
- **Transactions:** short; never hold one during a network call (email/cloud). Send email after commit (see `AuthService.register`).
- **Persistence:** trip-scoped entities carry the trip id; unique constraints for membership `(tripId,userId)` and idempotency; avoid N+1. Local schema is Hibernate `ddl-auto=update`.
- **Adapters:** mail (async, 5 s timeouts, 3 retries, backoff 1 s x2 with jitter, failure marks `FAILED_TO_SEND` without failing the trip transaction); cloud storage (3 s connect/5 s read, 2 retries, 500 ms backoff x2, 2 s max, full jitter).
- **Logging:** structured; request id and safe actor/action; never log passwords, JWTs, invite/verification/upload tokens or signed URLs.
- **Config:** `JWT_SECRET` has no default (Base64, >= 32 bytes); other env vars default to local Docker values.

## Tests
JUnit 5 + Mockito for services; MockMvc for controllers (status, shape, authorization matrix). Tests run on H2 (`Backend/src/test/resources/application.properties`). Run `cd Backend; .\mvnw.cmd test`.
