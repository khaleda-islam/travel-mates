# Travel Mates AI Development Instructions

These instructions apply to the entire Travel Mates monorepo. They are derived from:

- `specs/specs.md` — the reviewed/draft Iteration 1 behavioral specification
- `specs/contracts/interfaces.md` — REST, service, repository, and integration contracts
- `specs/contracts/domain.md` — entities, aggregate boundaries, and invariants
- `specs/implementation-plan.md` — wave gates, task scopes, and authorized files
- `specs/engineering-guardrails.md` — repository-wide engineering constitution
- `DOCS/01_roles_and_personas/`, `DOCS/02_user_stories/`, `DOCS/03_mvp/`, and `DOCS/04_requirements/` — source product documentation
- `Frontend/AGENTS.md` — generated Next.js-specific agent rules

## 1. Non-negotiable workflow

### Specification first

1. Before changing code, identify the exact user story (`US-xxx`), functional requirements (`FR-xxx`), acceptance criteria (`AC-xxx`), and implementation-plan task (`T-xxx`) being implemented.
2. Work on **one user story at a time**. Do not combine unrelated stories into one implementation.
3. Read the relevant sections of `specs/specs.md` and the relevant contract file before generating code, tests, migrations, or configuration.
4. Implement only behavior explicitly in scope for Iteration 1. Custom expense splits, settlement, payment execution, activity feeds, comments, offline sync, public trips, and other listed non-goals are prohibited.
5. If a required field, status code, permission, retry rule, threshold, persistence rule, or edge case is ambiguous, stop and ask the human. Never fill an unknown requirement with a “reasonable default.”
6. Do not begin implementation until the human pre-coding gate in `specs/specs.md §14` has been accepted. The current artifacts are Draft unless the document header says otherwise.

### Source control belongs to the human

Never run a git command. Do not stage, commit, push, branch, merge, rebase, stash, tag, amend, or otherwise alter git state. Leave all source-control operations to the human.

### Authorized file scope

Modify only the exact files listed in the active task in `specs/implementation-plan.md`. Do not broaden a task’s file set to avoid asking for a scope decision. Shared interfaces, DTOs, schemas, constants, and error contracts belong in Wave 0.

## 2. Product and Iteration 1 boundaries

Travel Mates is a private, mobile-first browser workspace organized around a trip:

- **Trip Organizer:** creates trips, manages metadata, manages invites, and removes members.
- **Trip Member:** logs equal-split expenses, views balances, adds calendar events, uploads media, and browses the gallery.
- **Non-Technical Attendee:** joins from a link and uses simple, touch-friendly, plain-language screens.

Iteration 1 includes only:

1. US-001 account registration and verification
2. US-002 login and 24-hour JWT session
3. US-003 trip workspace creation
4. US-004 reusable organizer invite links
5. US-005 invite-link joining
6. US-007 private-by-default membership isolation
7. US-008 equal-split expense creation
8. US-010 running net balances
9. US-013 calendar activity creation
10. US-016 direct cloud media upload and confirmation
11. US-017 shared responsive gallery browsing

Do not implement US-009 custom splits in Iteration 1. Expense shares include every active member and are equal except for a deterministic integer-cent remainder assigned to the payer.

## 3. Backend guidance: Spring Boot and Java

### Target stack

- Java 21.
- Spring Boot 3.x target architecture from the project specification.
- Spring Web MVC, Spring Security, Spring Data JPA/Hibernate, Jakarta Validation.
- MySQL 8 in deployed environments; H2 may be used only for isolated tests where the existing test setup requires it.
- REST JSON under `/api/v1`.

The current scaffold’s `Backend/pom.xml` declares Spring Boot `4.1.1`, while the project specification targets Spring Boot 3.x. Treat this as a blocking repository divergence: do not silently downgrade, upgrade, or rewrite the dependency manifest. Ask the human for a dedicated compatibility/version decision before changing the parent version or Boot-specific APIs.

### Package and layer conventions

Follow the existing feature-oriented package convention:

```text
com.onetrip.auth
com.onetrip.trip
com.onetrip.expense
com.onetrip.calendar
com.onetrip.media
```

Use clear boundaries:

- `controller/` or feature controllers: HTTP mapping, DTO binding, validation, status mapping; no domain calculations.
- `service/`: use cases, authorization orchestration, transactions, and domain rules.
- `repository/`: Spring Data interfaces and persistence queries only.
- `model/` or feature entities: JPA state and domain invariants.
- `dto/`: immutable request/response records with Jakarta Validation.
- `config/` and security classes: JWT filter, BCrypt, CORS, stateless sessions, health/readiness.
- `integration/`: Resend/SMTP and Cloudinary/S3 adapters; provider details must not leak into controllers.

Use constructor injection. Prefer records for immutable DTOs. Keep transactions short and never hold a database transaction open during a network call.

### Authentication and authorization

- Use stateless JWT access tokens with a 24-hour lifetime and no refresh token in Iteration 1.
- Protected requests use `Authorization: Bearer <JWT>`.
- Validate the JWT server-side on every protected request.
- Every trip-scoped read and write must verify active membership for the requested trip before protected data is read.
- Organizer-only operations: trip metadata changes, invite generation/revocation/regeneration, and member removal.
- Client route guards are UX only; they are never authorization.
- An organizer cannot remove their own membership in Iteration 1.
- Passwords must be BCrypt-hashed with cost factor >= 10. Never log, return, snapshot, or persist plaintext passwords or tokens.
- Missing/invalid credentials map to `401`; authenticated non-members/insufficient roles map to `403`; missing resources map to `404` according to the API contract.

The current `SecurityConfig` is a placeholder that permits all requests. Replace it only in the scoped authentication/access task; do not “fix” it opportunistically in unrelated story work.

### Backend financial rules

- Store all monetary values as MySQL `BIGINT` and Java `long` integer cents.
- Never use `double`, `float`, or floating-point arithmetic for money.
- Expense creation and all equal-split rows must commit transactionally.
- For `N` active members, split the expense across all `N` members.
- Assign any remainder cents deterministically to the payer.
- Every successful balance response must satisfy `sum(netBalanceCents) == 0`.
- If the invariant fails, return an explicit server error and diagnostic context; never return a plausible fallback balance.
- Use idempotency keys for expense creation retries.
- Do not add custom splits, participant exclusions, settlement calculations, or payment integrations.

### Backend API and errors

Use the contracts in `specs/contracts/interfaces.md` as authoritative. Use the standard JSON error envelope:

```json
{
  "timestamp": "ISO-8601",
  "status": 403,
  "error": "Forbidden",
  "message": "Plain-language explanation",
  "path": "/api/v1/..."
}
```

Required status semantics include `400`, `401`, `403`, `404`, `409`, `413`, `429`, `500`, and `503`. Do not expose stack traces, SQL, provider secrets, JWTs, invite tokens, upload tickets, or internal implementation details.

## 4. Frontend guidance: Next.js 16 and React 19

Read and obey `Frontend/AGENTS.md` before writing frontend code. It requires checking the relevant Next.js guide under the installed package’s `node_modules/next/dist/docs/`; do not rely on older Next.js assumptions.

### Target stack and structure

- Next.js 16 App Router.
- React 19 and TypeScript.
- Tailwind CSS 4 with the existing theme tokens.
- TanStack Query for server state.
- Axios through `Frontend/src/lib/api.ts`.
- Jest and React Testing Library.
- Hosted target: Vercel.

Keep route/page files thin. Put feature code in:

```text
Frontend/src/features/auth/
Frontend/src/features/trips/
Frontend/src/features/expenses/
Frontend/src/features/calendar/
Frontend/src/features/media/
```

Reuse shared UI components in `Frontend/src/components/ui/`. Put tests next to the file under test using the repository’s `*.test.tsx` convention.

### Frontend UX rules

- Mobile first from 360 px upward; design around the existing approximately 375 px guidance.
- No horizontal scrolling, clipped content, overlapping controls, or lost functionality at 360 px.
- Interactive controls need at least 44 px touch targets; reuse the shared `Button` and `TextField` where possible.
- Use theme tokens from `globals.css`; do not introduce raw Tailwind palette colors.
- Light theme only for Iteration 1.
- Use `font-display` for headings, `font-sans` for body, and `font-mono` for small uppercase labels.
- All text remains black/`text-foreground`, including buttons and cards.
- Use plain language for errors and empty states. Do not show raw error codes to users.
- Preserve form state on retryable network failures.
- Provide visible keyboard focus, readable labels, accessible semantics, and WCAG 2.1 AA contrast for key flows.
- Gallery interactions must support large tap targets, full-screen viewing, navigation, and authorized original-file download.

### Frontend data/session rules

- All backend calls go through the shared Axios client in `Frontend/src/lib/api.ts`.
- Do not create feature-local Axios clients.
- All authenticated requests send `Authorization: Bearer <JWT>`.
- Use the shared auth-token helper for browser token storage and expiry handling.
- TanStack Query hooks belong in the feature module and must define loading, error, retry, and cache invalidation behavior.
- Never call MySQL or cloud-provider APIs directly from the browser.
- Preserve invite context through registration/login and redirect back to the intended trip.
- On `401`, clear the expired token and route to login; on `403`, show a plain-language access message; on `404`, show a safe not-found/remediation message.

The current `Frontend/src/lib/api.ts` contains a redacted/incomplete authorization-header expression in the scaffold. Treat the public contract above as authoritative and fix that expression only in the scoped auth/API task; do not duplicate the malformed pattern.

## 5. Media upload rules

Use the sign/upload/confirm flow:

1. Browser requests `POST /api/v1/trips/{tripId}/media/sign`.
2. Backend issues a short-lived ticket and pre-signed Cloudinary/S3 URL.
3. Browser uploads binary directly to cloud storage.
4. Browser calls `POST /api/v1/trips/{tripId}/media/confirm`.
5. Backend validates ticket, storage key, MIME type, size, quota, and membership before creating `MediaItem`.

Limits:

- `image/jpeg`, `image/png`: maximum 10 MB per file.
- `video/mp4`: maximum 25 MB per file.
- Maximum confirmed aggregate storage per trip: 1 GB.
- Unconfirmed objects are not gallery-visible.

Approved adapter policies:

- Cloudinary/S3: 3-second connection timeout, 5-second read timeout, at most 2 retries, exponential backoff with 500 ms initial interval, multiplier 2.0, 2-second maximum, and full jitter.
- Resend/SMTP: asynchronous/non-blocking Spring `@Async`, 5-second connection/read timeout, at most 3 retries, exponential backoff with 1-second initial interval, multiplier 2.0, and jitter. Exhaustion logs a structured error and marks invitation delivery `FAILED_TO_SEND` without failing the trip transaction.

Never log signed URLs, upload tickets, invite tokens, verification tokens, or provider credentials.

## 6. MySQL and persistence

- Target MySQL 8 with foreign keys, trip-scoped indexes, and unique constraints for membership and idempotency.
- Keep tenant identifiers on every trip-scoped entity.
- Enforce invariants both in service logic and, where practical, with database constraints.
- Use migrations or the repository’s established schema mechanism; do not hand-edit production schema outside the authorized task.
- Avoid N+1 queries for trip membership, balance, and paginated gallery reads.
- Balance calculations must be deterministic and operate on integer cents.
- Do not store card numbers, CVVs, bank credentials, or payment-provider secrets.

Local development uses `Backend/docker-compose.yml` with MySQL 8.4, database `onetrip`, user `onetrip`, and port `3306`. Do not treat local Docker image version as permission to change the project’s MySQL 8 deployment target.

## 7. Gitflow and collaboration

The team’s workflow is Gitflow:

- `main`: release-ready code.
- `develop`: integration branch.
- `feature/US-xxx-<slug>`: one user story per feature branch.

Agents do not run git commands. The human creates, switches, commits, merges, pushes, and deletes branches. An agent may state the suggested branch name in its handoff but must not create it.

Keep story work reviewable:

- One story per branch/implementation scope.
- Link code/tests/migrations to `US-xxx`, `FR-xxx`, and `AC-xxx`.
- Do not mix refactors, dependency upgrades, formatting-only changes, or unrelated stories into a story branch.
- Respect wave gates: do not start a later implementation wave until the human confirms the prior gate and tests are green.

## 8. Testing and definition of done

Every story task must include:

- Backend unit tests with JUnit 5/Mockito where applicable.
- Backend API/integration tests with MockMvc and repository/provider stubs where applicable.
- Frontend Jest/React Testing Library tests for components/hooks and browser-flow tests where specified.
- Acceptance checks mapped directly to the story’s Given/When/Then criteria.
- Regression checks for tenant isolation and the zero-sum balance invariant.

Before a task is complete, run the smallest relevant checks:

```bash
# Backend
cd Backend
./mvnw test

# Frontend
cd Frontend
npm test
npm run lint
npm run build
```

Do not claim success when a required command was not run or failed. If dependencies are missing, report the exact failure and ask before changing dependency manifests.

## 9. Observability and privacy

- Emit structured JSON logs for state transitions and failures.
- Include request ID and safe actor/action context.
- Never put passwords, JWTs, invite/verification/upload tokens, signed URLs, or unnecessary PII in logs, metrics, traces, snapshots, or test fixtures.
- Add at least one counter and latency histogram for significant new API/provider behavior.
- Health/readiness checks must expose required DB/storage dependency status without leaking credentials.
- Preserve the 30-day operational requirement for account/workspace deletion, but do not implement deletion in Iteration 1 unless a later approved task changes scope.

## 10. Stop conditions

Stop and ask the human before proceeding when:

- The requested behavior is outside the 11 Iteration 1 stories.
- A contract conflicts with `specs/` or the source DOCS.
- The implementation requires changing Spring Boot, Next.js, Java, MySQL, or runtime dependency versions.
- A response status, error shape, permission, token lifetime, retry policy, media limit, or NFR threshold is unspecified.
- A task needs a file outside its authorized scope.
- A schema change could affect another story or shared invariant.
- The zero-sum ledger or tenant-isolation invariant cannot be preserved.
- A provider, secret, credential, or personal-data handling decision is unclear.

When stopping, identify the exact story/task and the smallest decision required. Do not silently proceed with a fallback.

