# Engineering Guardrails
_Version: 1.0 | Owner: Team 6 (COMP313 Capstone Team) | Applies to: Travel Mates Iteration 1 and later story implementations_

## 1. Source control

- Source control belongs exclusively to the human.
- AI agents must not run any git command or change repository git state.
- Agents must not stage, commit, branch, merge, rebase, push, or open pull requests.

## 2. Specification-first development

- Every implementation task must reference one or more approved user stories and this specification before code, tests, or migrations are generated.
- Work is generated one story at a time using the story-specific scope in `specs/specs.md`.
- If a required behavior is ambiguous or absent from the spec, stop and ask the human; do not infer a default.
- No implementation begins before the pre-coding review gate passes.

## 3. Authorized file scope

- An agent may modify only the exact files listed in its implementation-plan task.
- Shared interfaces, types, schemas, and constants must be created in Wave 0.
- Agents must not modify unrelated authentication, persistence, infrastructure, or configuration files.

## 4. Authentication and authorization

- Protected endpoints require a validated JWT in `Authorization: Bearer <JWT>`.
- Every trip-scoped read and write requires an active membership check on the server.
- Organizer-only operations must enforce organizer role on the server.
- Client-side route guards are UX aids, never authorization.
- Passwords use BCrypt with cost factor >= 10; plaintext credentials and tokens never enter logs or test snapshots.

## 5. Data and financial integrity

- Money is represented as BIGINT integer cents.
- Every committed expense state must preserve `sum(net balances) == 0`.
- Expense writes and split rows are transactional.
- Custom splits, payment execution, and settlement behavior are prohibited in Iteration 1.

## 6. Media and privacy

- Only `image/jpeg`, `image/png`, and `video/mp4` are accepted.
- Enforce 10 MB image, 25 MB video, and 1 GB per-trip aggregate limits server-side.
- Binary uploads go directly to the configured cloud provider through short-lived signed instructions.
- Media is not visible until backend confirmation succeeds.
- Do not log invite tokens, verification tokens, upload tickets, signed URLs, passwords, or unnecessary PII.
- TLS 1.2+ is required for API and media transfer.

## 7. Error handling and retries

- Use the standard JSON error envelope defined in `specs/contracts/interfaces.md`.
- Do not swallow exceptions or return success-shaped fallbacks.
- Provider failures return explicit `503` responses where applicable.
- Retry side-effecting provider calls only with bounded exponential backoff and jitter plus an idempotency strategy.
- Do not hold database transactions open across network calls.

## 8. Dependencies and architecture

- Frontend code uses backend APIs; it never connects directly to MySQL.
- Backend persistence uses repositories; controllers do not contain business rules.
- External mail and cloud-storage calls use adapters.
- New runtime dependencies require human review and pinned versions.

## 9. Testing and quality

- Every new business logic path has unit and integration coverage.
- New service/business logic maintains >= 70% automated coverage.
- Tests use real assertions and isolated fixtures.
- Contract tests cover authorization, error envelopes, zero-sum balance, invite expiry/revocation, media limits, and responsive/accessibility requirements.
- Lint, type checks, and relevant builds must pass before a task is complete.

## 10. Observability

- Add structured JSON logs for write transitions and failures.
- Include request ID and safe actor/action context; exclude PII and secrets.
- Add counters and latency histograms for significant API/provider paths.
- Health/readiness checks must expose required dependency status without leaking credentials.

