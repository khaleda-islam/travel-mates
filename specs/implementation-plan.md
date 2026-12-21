# Implementation Plan: Travel Mates Iteration 1 MVP
_Spec version: 1.0 | Plan version: 1.0 | Owner: Team 6 (COMP313 Capstone Team) — PBAC Lead (Ifeanyi Njoku) | Status: Draft_
_Spec: [specs.md](specs.md)_

## Concurrency model

Tasks within a wave have no mutual dependencies and may be executed by separate agents. Waves are hard synchronization points: every task in Wave N must be verified complete and the human gate must pass before Wave N+1 starts.

No task may begin until the pre-coding spec gate in `specs/specs.md §14` is accepted. Every task is executed one user story at a time and must consult the relevant story and linked FR/AC before changing code.

## Legend

| Symbol | Meaning |
|---|---|
| ⬜ | Pending |
| 🔵 | In progress |
| ✅ | Complete |
| 🔴 | Blocked |

## Task Registry

| Task ID | Wave | Name | Implements | Depends on | Status |
|---|---:|---|---|---|---|
| T-001 | 0 | Persistence schema foundations | Domain contract, US-001–US-017 | — | ⬜ |
| T-002 | 0 | Shared financial types | FR-007, FR-009 | — | ⬜ |
| T-003 | 0 | Shared calendar/media DTO contracts | FR-013, FR-017–018 | — | ⬜ |
| T-004 | 0 | Authorization contract and error envelope | FR-006, NFR-005 | — | ⬜ |
| T-005 | 1 | User and verification domain | FR-001–003 | T-001, T-002 | ⬜ |
| T-006 | 1 | Trip and membership domain | FR-004–006 | T-001, T-004 | ⬜ |
| T-007 | 1 | Invite-token domain | FR-004–005 | T-001, T-004 | ⬜ |
| T-008 | 1 | Membership authorization policy | FR-006, NFR-005 | T-004 | ⬜ |
| T-009 | 2 | Authentication application services | FR-001–003 | T-005 | ⬜ |
| T-010 | 2 | Trip application service | US-003, FR-026 | T-006 | ⬜ |
| T-011 | 2 | Invite and join application service | FR-004–005 | T-006, T-007, T-008 | ⬜ |
| T-012 | 2 | Authorization service implementation | FR-006 | T-008 | ⬜ |
| T-013 | 2 | Transactional mail adapter | FR-001, FR-004 | T-003 | ⬜ |
| T-014 | 3 | Authentication REST endpoints | FR-001–003 | T-009, T-013 | ⬜ |
| T-015 | 3 | Trip REST endpoints | US-003, FR-026, FR-006 | T-010, T-012 | ⬜ |
| T-016 | 3 | Invite/join REST endpoints | FR-004–005 | T-011, T-012 | ⬜ |
| T-017 | 1 | Expense and split domain | FR-007, FR-009 | T-001, T-002 | ⬜ |
| T-018 | 2 | Expense and balance application service | FR-007, FR-009 | T-017 | ⬜ |
| T-019 | 1 | Calendar event domain | FR-013–014 | T-001, T-003 | ⬜ |
| T-020 | 1 | Media and upload-ticket domain | FR-017–018 | T-001, T-003 | ⬜ |
| T-021 | 3 | Expense and balance REST endpoints | US-008, US-010 | T-018, T-012 | ⬜ |
| T-022 | 3 | Calendar REST endpoints | US-013 | T-019, T-012 | ⬜ |
| T-023 | 4 | Cloud-storage adapter | FR-017 | T-020 | ⬜ |
| T-024 | 4 | Media sign/confirm/list endpoints | US-016, US-017 | T-020, T-012 | ⬜ |
| T-025 | 5 | Balance invariant and observability | NFR-003, NFR-016 | T-021 | ⬜ |
| T-026 | 6 | Financial unit/integration tests | AC-012–015, SC-009–012 | T-018, T-021, T-025 | ⬜ |
| T-027 | 6 | Calendar contract tests | AC-016–017, SC-013–014 | T-022 | ⬜ |
| T-028 | 6 | Auth/access contract tests | AC-001–011, SC-001–008 | T-014, T-015, T-016 | ⬜ |
| T-029 | 6 | Media contract tests | AC-018–022, SC-015–019 | T-024 | ⬜ |
| T-030 | 6 | Frontend acceptance tests | AC-023–024, SC-020–021 | T-031, T-032, T-033 | ⬜ |
| T-031 | 5 | Responsive and accessibility implementation | FR-021–025, NFR-012–014 | T-014, T-021, T-022, T-024 | ⬜ |
| T-032 | 5 | Frontend API/query integration | All frontend stories | T-014, T-016, T-021, T-022, T-024 | ⬜ |
| T-033 | 5 | Frontend error/session behavior | FR-003, FR-005, FR-006 | T-014, T-016 | ⬜ |
| T-034 | 7 | Full scenario catalog verification | All AC/SC | T-026, T-027, T-028, T-029, T-030 | ⬜ |
| T-035 | 6 | Performance and concurrency validation | NFR-001–003, NFR-007–008 | T-021, T-022, T-024 | ⬜ |
| T-036 | 7 | CI quality and spec gate | NFR-015 | T-026, T-027, T-028, T-029, T-030 | ⬜ |
| T-037 | 7 | Deployment configuration and health checks | NFR-006, NFR-009, NFR-017 | T-014, T-024 | ⬜ |
| T-038 | 7 | Backup and recovery runbook | NFR-011, NFR-018 | T-001 | ⬜ |
| T-039 | 7 | Security review and threat-model evidence | NFR-004–006, NFR-018–019 | T-028, T-029 | ⬜ |
| T-040 | 7 | Release alerts and operational runbook | Section 11, NFR-009, NFR-016–017 | T-025 | ⬜ |

## Dependency Graph

```mermaid
flowchart TD
  subgraph W0["Wave 0 — Foundations"]
    T001["T-001 Schema"]
    T002["T-002 Financial types"]
    T003["T-003 DTO contracts"]
    T004["T-004 Auth/error contract"]
  end
  subgraph W1["Wave 1 — Domain"]
    T005["T-005 User"]
    T006["T-006 Trip/member"]
    T007["T-007 Invites"]
    T008["T-008 Auth policy"]
    T017["T-017 Expense"]
    T019["T-019 Calendar"]
    T020["T-020 Media"]
  end
  subgraph W2["Wave 2 — Application"]
    T009["T-009 Auth services"]
    T010["T-010 Trip service"]
    T011["T-011 Invite service"]
    T012["T-012 Authorization"]
    T013["T-013 Mail adapter"]
    T018["T-018 Expense/balance"]
  end
  subgraph W3["Wave 3 — API"]
    T014["T-014 Auth API"]
    T015["T-015 Trip API"]
    T016["T-016 Invite API"]
    T021["T-021 Expense/balance API"]
    T022["T-022 Calendar API"]
  end
  subgraph W4["Wave 4 — Integrations"]
    T023["T-023 Cloud adapter"]
    T024["T-024 Media API"]
  end
  subgraph W5["Wave 5 — Cross-cutting"]
    T025["T-025 Balance observability"]
    T031["T-031 Responsive/accessibility"]
    T032["T-032 Frontend integration"]
    T033["T-033 Frontend errors"]
  end
  subgraph W6["Wave 6 — Test completion"]
    T026["T-026 Financial tests"]
    T027["T-027 Calendar tests"]
    T028["T-028 Auth/access tests"]
    T029["T-029 Media tests"]
    T030["T-030 Frontend tests"]
    T035["T-035 Performance"]
  end
  subgraph W7["Wave 7 — Production readiness"]
    T034["T-034 Scenario verification"]
    T036["T-036 CI"]
    T037["T-037 Deployment/health"]
    T038["T-038 Backup/recovery"]
    T039["T-039 Security review"]
    T040["T-040 Alerts/runbook"]
  end
  T001 --> T005 & T006 & T007 & T017 & T019 & T020
  T002 --> T005 & T017
  T003 --> T019 & T020 & T013
  T004 --> T006 & T007 & T008
  T005 --> T009
  T006 --> T010 & T011
  T007 --> T011
  T008 --> T012
  T009 --> T014
  T010 --> T015
  T011 --> T016
  T012 --> T015 & T016 & T018 & T021 & T022 & T024
  T013 --> T014
  T017 --> T018
  T018 --> T021
  T019 --> T022
  T020 --> T023 & T024
  T014 --> T031 & T032
  T015 --> T032
  T016 --> T032
  T021 --> T025 & T031 & T032
  T022 --> T031 & T032
  T024 --> T031 & T032
  T032 --> T030
  T031 --> T030
  T033 --> T030
  T014 --> T033
  T016 --> T033
  T025 --> T026 & T040
  T026 --> T034 & T035
  T027 --> T034
  T028 --> T034 & T039
  T029 --> T034 & T039
  T030 --> T034
```

## Wave gates

### Wave 0 — Foundations

- [ ] Shared schema, types, DTOs, authorization rules, and error envelope are reviewed.
- [ ] No application behavior was implemented outside foundation contracts.
- [ ] Every shared interface used later is frozen.
- [ ] Human gate approval recorded before Wave 1.

### Wave 1 — Domain

- [ ] User, trip, membership, invite, expense, calendar, and media invariants are implemented.
- [ ] Domain unit tests cover zero-sum, invite expiry, file limits, and trip boundary rules.
- [ ] No domain task modifies another task's authorized files.
- [ ] Human gate approval recorded before Wave 2.

### Wave 2 — Application

- [ ] Services orchestrate domain rules and repositories without controller logic.
- [ ] Mail and authorization behavior is explicit and testable.
- [ ] Transactions do not span provider network calls.
- [ ] Human gate approval recorded before Wave 3.

### Wave 3 — API

- [ ] API routes match `specs/contracts/interfaces.md`.
- [ ] Standard errors and auth status behavior are tested.
- [ ] Contract responses do not expose secrets or unauthorized data.
- [ ] Human gate approval recorded before Wave 4.

### Wave 4 — Integrations

- [ ] Cloud provider adapter uses short-lived tickets and validates confirmation metadata.
- [ ] Provider failures return explicit errors and do not create phantom records.
- [ ] Stub-based integration tests pass.
- [ ] Human gate approval recorded before Wave 5.

### Wave 5 — Cross-cutting

- [ ] Responsive/accessibility requirements are implemented.
- [ ] Frontend query/session/error handling preserves retryable state.
- [ ] Metrics and structured logs meet NFR constraints without PII/secrets.
- [ ] Human gate approval recorded before Wave 6.

### Wave 6 — Test completion

- [ ] Every AC and scenario has a passing automated or documented manual check.
- [ ] Performance, concurrency, browser, 360 px, and accessibility checks are recorded.
- [ ] No regression exists in tenant isolation or zero-sum balance.
- [ ] Human gate approval recorded before Wave 7.

### Wave 7 — Production readiness

- [ ] CI blocks implementation without an accepted spec and runs tests/lint/coverage/security checks.
- [ ] TLS, health checks, deployment configuration, backup/restore, alerts, and runbooks are verified.
- [ ] Security review signs off on auth, authorization, token handling, and media upload.
- [ ] Release gate in `specs/specs.md §14` passes.

## Per-task briefs

Each brief is intentionally bounded to exact files. A task may not create or modify files outside its list.

### T-001 — Persistence schema foundations

| Field | Definition |
|---|---|
| Wave | 0 |
| Objective | Define MySQL migrations for users, trips, memberships, tokens, expenses, splits, events, upload tickets, and media metadata with foreign keys and indexes. |
| Implements | Domain contract; US-001–US-017 |
| Authorized files | `Backend/src/main/resources/db/migration/V1__one_trip_iteration1.sql`; `Backend/src/test/resources/db/schema.sql` |
| Inputs | `specs/contracts/domain.md` |
| Outputs | Tables, constraints, indexes, and quota-supporting columns |
| Done | Schema applies cleanly; trip FKs and unique membership/idempotency constraints exist; no payment credential columns; schema tests pass |
| Tests | Migration/application-context test |

### T-002 — Shared financial types

| Field | Definition |
|---|---|
| Wave | 0 |
| Objective | Define integer-cent value types and balance DTO contracts. |
| Implements | FR-007, FR-009 |
| Authorized files | `Backend/src/main/java/com/onetrip/dto/MoneyCents.java`; `Backend/src/main/java/com/onetrip/dto/BalanceSummary.java`; `Backend/src/test/java/com/onetrip/dto/MoneyCentsTest.java` |
| Inputs | `specs/contracts/domain.md`, `specs/contracts/interfaces.md` |
| Outputs | Type-safe cents and balance representations |
| Done | Reject invalid amounts; preserve signed balances; tests prove no floating-point use |
| Tests | Unit/property tests |

### T-003 — Shared calendar/media DTO contracts

| Field | Definition |
|---|---|
| Wave | 0 |
| Objective | Freeze request/response records for calendar and media APIs. |
| Implements | FR-013–018 |
| Authorized files | `Backend/src/main/java/com/onetrip/dto/CalendarDtos.java`; `Backend/src/main/java/com/onetrip/dto/MediaDtos.java`; `Backend/src/test/java/com/onetrip/dto/ContractDtoTest.java` |
| Inputs | `specs/contracts/interfaces.md` |
| Outputs | Validated request records and response records |
| Done | Fields, MIME enum, byte constraints, and response shapes match the contract |
| Tests | Jakarta-validation tests |

### T-004 — Authorization contract and error envelope

| Field | Definition |
|---|---|
| Wave | 0 |
| Objective | Freeze authorization roles/statuses and standard API errors. |
| Implements | FR-006, NFR-005 |
| Authorized files | `Backend/src/main/java/com/onetrip/dto/ApiError.java`; `Backend/src/main/java/com/onetrip/model/Role.java`; `Backend/src/main/java/com/onetrip/model/MembershipStatus.java`; `Backend/src/test/java/com/onetrip/security/AuthorizationContractTest.java` |
| Inputs | `specs/specs.md §5–§7`, `specs/contracts/interfaces.md` |
| Outputs | Shared error and membership vocabulary |
| Done | 401/403/404/409/413/429/500/503 mapping is represented; no client-supplied role is trusted |
| Tests | Contract unit tests |

### T-005 — User and verification domain

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Implement User and verification-token entities with lifecycle invariants. |
| Implements | FR-001–002 |
| Authorized files | `Backend/src/main/java/com/onetrip/model/User.java`; `Backend/src/main/java/com/onetrip/model/VerificationToken.java`; `Backend/src/test/java/com/onetrip/model/UserTest.java` |
| Inputs | `Backend/src/main/java/com/onetrip/dto/MoneyCents.java`; schema migration |
| Outputs | Unverified/verified lifecycle model |
| Done | Unique normalized email; token expiry/use invalidation; no password exposure |
| Tests | JUnit 5 domain tests |

### T-006 — Trip and membership domain

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Implement Trip and Membership entities, organizer role, active/removed status, and trip-date invariants. |
| Implements | US-003, US-007 |
| Authorized files | `Backend/src/main/java/com/onetrip/model/Trip.java`; `Backend/src/main/java/com/onetrip/model/Membership.java`; `Backend/src/test/java/com/onetrip/model/TripMembershipTest.java` |
| Inputs | T-001, T-004 |
| Outputs | Tenant aggregate model |
| Done | Organizer membership is created with trip; date range validation; removed status blocks access |
| Tests | JUnit 5 |

### T-007 — Invite-token domain

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Implement seven-day reusable invite token lifecycle and immediate revocation. |
| Implements | FR-004–005 |
| Authorized files | `Backend/src/main/java/com/onetrip/model/InviteToken.java`; `Backend/src/test/java/com/onetrip/model/InviteTokenTest.java` |
| Inputs | T-001, T-004 |
| Outputs | Token expiry/revocation rules |
| Done | Active-token uniqueness; expiry exactly seven days; revocation invalidates existing token |
| Tests | Boundary-time and idempotency tests |

### T-008 — Membership authorization policy

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Define the server-side policy for active membership and organizer-only operations. |
| Implements | FR-006, NFR-005 |
| Authorized files | `Backend/src/main/java/com/onetrip/security/MembershipPolicy.java`; `Backend/src/test/java/com/onetrip/security/MembershipPolicyTest.java` |
| Inputs | T-004, T-006 |
| Outputs | Reusable policy contract |
| Done | Cross-trip, removed-member, and non-organizer cases are rejected |
| Tests | Authorization matrix unit tests |

### T-009 — Authentication application services

| Field | Definition |
|---|---|
| Wave | 2 |
| Objective | Implement registration, verification, login, BCrypt, JWT issuance, and pending-invite preservation. |
| Implements | FR-001–003 |
| Authorized files | `Backend/src/main/java/com/onetrip/service/AuthService.java`; `Backend/src/main/java/com/onetrip/config/JwtService.java`; `Backend/src/test/java/com/onetrip/service/AuthServiceTest.java` |
| Inputs | T-005, T-004 |
| Outputs | Auth use cases |
| Done | 24-hour JWT; no token before verification; duplicate and invalid credential behavior |
| Tests | JUnit/Mockito |

### T-010 — Trip application service

| Field | Definition |
|---|---|
| Wave | 2 |
| Objective | Implement trip creation, list, read, and organizer metadata update. |
| Implements | US-003 |
| Authorized files | `Backend/src/main/java/com/onetrip/service/TripService.java`; `Backend/src/test/java/com/onetrip/service/TripServiceTest.java` |
| Inputs | T-006, T-008 |
| Outputs | Trip use cases |
| Done | Organizer membership is created atomically with trip; unauthorized update rejected |
| Tests | JUnit/Mockito |

### T-011 — Invite and join application service

| Field | Definition |
|---|---|
| Wave | 2 |
| Objective | Implement invite generation/revocation and idempotent join flow. |
| Implements | FR-004–005 |
| Authorized files | `Backend/src/main/java/com/onetrip/service/InviteService.java`; `Backend/src/test/java/com/onetrip/service/InviteServiceTest.java` |
| Inputs | T-006, T-007, T-008 |
| Outputs | Invite/join use cases |
| Done | Seven-day link, organizer-only management, repeated join idempotency, removed-member rejection |
| Tests | JUnit/Mockito |

### T-012 — Authorization service implementation

| Field | Definition |
|---|---|
| Wave | 2 |
| Objective | Implement reusable authorization checks used by every trip-scoped service/controller. |
| Implements | FR-006 |
| Authorized files | `Backend/src/main/java/com/onetrip/service/AuthorizationService.java`; `Backend/src/test/java/com/onetrip/service/AuthorizationServiceTest.java` |
| Inputs | T-008 |
| Outputs | Active-member and organizer guards |
| Done | All denial paths map to the standard exception contract; no data access before guard |
| Tests | Matrix tests |

### T-013 — Transactional mail adapter

| Field | Definition |
|---|---|
| Wave | 2 |
| Objective | Wrap Resend/SMTP behind an adapter for verification and invitations. |
| Implements | FR-001, FR-004 |
| Authorized files | `Backend/src/main/java/com/onetrip/integration/MailSender.java`; `Backend/src/main/java/com/onetrip/integration/TransactionalMailAdapter.java`; `Backend/src/test/java/com/onetrip/integration/TransactionalMailAdapterTest.java` |
| Inputs | T-003, T-009 |
| Outputs | Provider-independent mail boundary |
| Done | No password/token logging; provider failure maps to explicit service error; stub tests pass |
| Tests | Adapter contract tests |

### T-014 — Authentication REST endpoints

| Field | Definition |
|---|---|
| Wave | 3 |
| Objective | Expose register, verify, and login endpoints with validation and error mapping. |
| Implements | US-001, US-002 |
| Authorized files | `Backend/src/main/java/com/onetrip/controller/AuthController.java`; `Backend/src/main/java/com/onetrip/config/SecurityConfig.java`; `Backend/src/test/java/com/onetrip/controller/AuthControllerTest.java` |
| Inputs | T-009, T-013 |
| Outputs | `/api/v1/auth/*` |
| Done | Statuses and response shapes match interfaces; JWT filter accepts Bearer header |
| Tests | MockMvc |

### T-015 — Trip REST endpoints

| Field | Definition |
|---|---|
| Wave | 3 |
| Objective | Expose trip create/list/read/update/remove-member endpoints. |
| Implements | US-003, US-007 |
| Authorized files | `Backend/src/main/java/com/onetrip/controller/TripController.java`; `Backend/src/test/java/com/onetrip/controller/TripControllerTest.java` |
| Inputs | T-010, T-012 |
| Outputs | `/api/v1/trips*` |
| Done | Organizer/member status checks and standard errors match contract |
| Tests | MockMvc authorization matrix |

### T-016 — Invite/join REST endpoints

| Field | Definition |
|---|---|
| Wave | 3 |
| Objective | Expose invite preview, generate, email, revoke, and join endpoints. |
| Implements | US-004, US-005 |
| Authorized files | `Backend/src/main/java/com/onetrip/controller/InviteController.java`; `Backend/src/test/java/com/onetrip/controller/InviteControllerTest.java` |
| Inputs | T-011, T-012, T-014 |
| Outputs | `/api/v1/invites*`, `/api/v1/trips/{tripId}/invites*` |
| Done | Seven-day expiry/revocation and pending-context behavior are contract-tested |
| Tests | MockMvc |

### T-017 — Expense and split domain

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Implement expense and equal-split entities with integer-cent and remainder invariants. |
| Implements | FR-007, FR-009 |
| Authorized files | `Backend/src/main/java/com/onetrip/model/Expense.java`; `Backend/src/main/java/com/onetrip/model/ExpenseSplit.java`; `Backend/src/test/java/com/onetrip/model/ExpenseSplitTest.java` |
| Inputs | T-001, T-002, T-008 |
| Outputs | Ledger domain model |
| Done | Equal split totals exactly; payer receives deterministic remainder; custom split rejected |
| Tests | Property tests |

### T-018 — Expense and balance application service

| Field | Definition |
|---|---|
| Wave | 2 |
| Objective | Implement transactional expense creation and balance calculation. |
| Implements | US-008, US-010 |
| Authorized files | `Backend/src/main/java/com/onetrip/service/ExpenseService.java`; `Backend/src/main/java/com/onetrip/service/BalanceService.java`; `Backend/src/test/java/com/onetrip/service/BalanceServiceTest.java` |
| Inputs | T-017, T-012 |
| Outputs | Expense and balance use cases |
| Done | Every committed state is zero-sum; idempotency prevents duplicate retries |
| Tests | JUnit/Mockito/property tests |

### T-019 — Calendar event domain

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Implement calendar-event validation and trip-boundary invariant. |
| Implements | FR-013–014 |
| Authorized files | `Backend/src/main/java/com/onetrip/model/CalendarEvent.java`; `Backend/src/test/java/com/onetrip/model/CalendarEventTest.java` |
| Inputs | T-001, T-003, T-008 |
| Outputs | Event domain model |
| Done | Start/end and optional trip-boundary validation is explicit |
| Tests | JUnit 5 |

### T-020 — Media and upload-ticket domain

| Field | Definition |
|---|---|
| Wave | 1 |
| Objective | Implement MediaItem and one-time upload-ticket invariants. |
| Implements | FR-017–018 |
| Authorized files | `Backend/src/main/java/com/onetrip/model/MediaItem.java`; `Backend/src/main/java/com/onetrip/model/UploadTicket.java`; `Backend/src/test/java/com/onetrip/model/MediaItemTest.java` |
| Inputs | T-001, T-003, T-008 |
| Outputs | Media metadata and ticket domain |
| Done | MIME/file/quota rules and ticket expiry/use are enforced |
| Tests | JUnit 5 |

### T-021 — Expense and balance REST endpoints

| Field | Definition |
|---|---|
| Wave | 3 |
| Objective | Expose expense creation/list and balance summary endpoints. |
| Implements | US-008, US-010 |
| Authorized files | `Backend/src/main/java/com/onetrip/controller/ExpenseController.java`; `Backend/src/test/java/com/onetrip/controller/ExpenseControllerTest.java` |
| Inputs | T-018, T-012 |
| Outputs | `/api/v1/trips/{tripId}/expenses`, `/balances` |
| Done | Request/response shapes, zero-sum response, idempotency, and error envelope match contract |
| Tests | MockMvc and repository integration |

### T-022 — Calendar REST endpoints

| Field | Definition |
|---|---|
| Wave | 3 |
| Objective | Expose calendar event create/list endpoints. |
| Implements | US-013 |
| Authorized files | `Backend/src/main/java/com/onetrip/controller/CalendarController.java`; `Backend/src/test/java/com/onetrip/controller/CalendarControllerTest.java` |
| Inputs | T-019, T-012 |
| Outputs | `/api/v1/trips/{tripId}/events` |
| Done | Chronological listing and boundary validation match contract |
| Tests | MockMvc |

### T-023 — Cloud-storage adapter

| Field | Definition |
|---|---|
| Wave | 4 |
| Objective | Wrap Cloudinary/S3 signing and object metadata verification. |
| Implements | FR-017 |
| Authorized files | `Backend/src/main/java/com/onetrip/integration/CloudStorageAdapter.java`; `Backend/src/test/java/com/onetrip/integration/CloudStorageAdapterTest.java` |
| Inputs | T-020 |
| Outputs | Provider-independent sign/verify boundary |
| Done | Short-lived URL/ticket, timeout, metadata verification, and explicit provider failure |
| Tests | Stub contract tests |

### T-024 — Media sign/confirm/list endpoints

| Field | Definition |
|---|---|
| Wave | 4 |
| Objective | Expose media ticket, confirmation, listing, and authorized download operations. |
| Implements | US-016, US-017 |
| Authorized files | `Backend/src/main/java/com/onetrip/controller/MediaController.java`; `Backend/src/main/java/com/onetrip/service/MediaService.java`; `Backend/src/test/java/com/onetrip/controller/MediaControllerTest.java` |
| Inputs | T-020, T-023, T-012 |
| Outputs | `/api/v1/trips/{tripId}/media*` |
| Done | No unconfirmed object is listed; limits/quota and member authorization pass |
| Tests | MockMvc and provider stubs |

### T-025 — Balance invariant and observability

| Field | Definition |
|---|---|
| Wave | 5 |
| Objective | Add invariant counters, latency metrics, and structured logs for ledger operations. |
| Implements | NFR-003, NFR-016 |
| Authorized files | `Backend/src/main/java/com/onetrip/observability/ExpenseMetrics.java`; `Backend/src/main/java/com/onetrip/observability/StructuredActionLogger.java`; `Backend/src/test/java/com/onetrip/observability/ExpenseMetricsTest.java` |
| Inputs | T-021 |
| Outputs | Metrics/log signals without secrets or PII |
| Done | Counters/histograms and invariant-failure diagnostics are observable |
| Tests | Unit and log-redaction tests |

### T-026 — Financial unit/integration tests

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Complete end-to-end ledger tests for equal split, remainder, idempotency, and zero-sum. |
| Implements | AC-012–015, SC-009–012 |
| Authorized files | `Backend/src/test/java/com/onetrip/acceptance/ExpenseAcceptanceTest.java`; `Backend/src/test/java/com/onetrip/acceptance/BalanceAcceptanceTest.java` |
| Inputs | T-018, T-021, T-025 |
| Outputs | Passing financial scenario evidence |
| Done | Includes concurrent/retry and custom-split rejection cases |
| Tests | JUnit, MockMvc, property tests |

### T-027 — Calendar contract tests

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Verify event creation, ordering, date boundaries, and invalid intervals. |
| Implements | AC-016–017, SC-013–014 |
| Authorized files | `Backend/src/test/java/com/onetrip/acceptance/CalendarAcceptanceTest.java` |
| Inputs | T-022 |
| Outputs | Passing calendar evidence |
| Done | No partial writes on invalid events |
| Tests | MockMvc/integration |

### T-028 — Auth/access contract tests

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Verify account lifecycle, JWT expiry, invite flow, cross-trip isolation, and removal. |
| Implements | AC-001–011, SC-001–008 |
| Authorized files | `Backend/src/test/java/com/onetrip/acceptance/AuthAccessAcceptanceTest.java` |
| Inputs | T-014, T-015, T-016 |
| Outputs | Full authorization matrix |
| Done | Every protected endpoint denies cross-tenant access before data return |
| Tests | MockMvc/integration |

### T-029 — Media contract tests

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Verify sign/upload/confirm/list/download, MIME/size/quota, ticket lifecycle, and provider failure. |
| Implements | AC-018–022, SC-015–019 |
| Authorized files | `Backend/src/test/java/com/onetrip/acceptance/MediaAcceptanceTest.java` |
| Inputs | T-024 |
| Outputs | Media evidence |
| Done | Orphan upload is not gallery-visible; removed members cannot download |
| Tests | MockMvc/provider stubs |

### T-030 — Frontend acceptance tests

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Verify responsive, accessible user journeys for join, budget, calendar, upload, and gallery. |
| Implements | AC-023–024, SC-020–021 |
| Authorized files | `Frontend/src/app/login/page.test.tsx`; `Frontend/src/app/join/[token]/page.test.tsx`; `Frontend/src/components/trips/TripWorkspace.accessibility.test.tsx`; `Frontend/src/components/expenses/ExpenseForm.accessibility.test.tsx`; `Frontend/src/components/calendar/EventForm.accessibility.test.tsx`; `Frontend/src/components/gallery/GalleryGrid.accessibility.test.tsx`; `Frontend/tests/mvp-flows.spec.ts` |
| Inputs | T-032, T-033, T-031 |
| Outputs | Browser and component acceptance evidence |
| Done | Keyboard, touch, 360 px, and media-viewer scenarios pass |
| Tests | Jest/RTL and configured browser runner |

### T-031 — Responsive and accessibility implementation

| Field | Definition |
|---|---|
| Wave | 5 |
| Objective | Implement mobile-first layouts, touch targets, focus states, labels, and accessible gallery interactions. |
| Implements | FR-021–025, NFR-012–014 |
| Authorized files | `Frontend/src/app/globals.css`; `Frontend/src/components/ui/Button.tsx`; `Frontend/src/components/ui/Modal.tsx`; `Frontend/src/components/trips/TripLayout.tsx`; `Frontend/src/components/gallery/GalleryGrid.tsx`; `Frontend/src/components/gallery/MediaViewer.tsx` |
| Inputs | T-014, T-021, T-022, T-024 |
| Outputs | Responsive/accessibility UI |
| Done | No horizontal scroll at 360 px; focus and contrast checks pass |
| Tests | RTL/accessibility tests |

### T-032 — Frontend API/query integration

| Field | Definition |
|---|---|
| Wave | 5 |
| Objective | Connect frontend feature screens to versioned API contracts with TanStack Query and Axios. |
| Implements | All frontend story surfaces |
| Authorized files | `Frontend/src/lib/api.ts`; `Frontend/src/lib/query-client.ts`; `Frontend/src/app/providers.tsx`; `Frontend/src/components/trips/TripWorkspace.tsx`; `Frontend/src/components/expenses/ExpenseForm.tsx`; `Frontend/src/components/expenses/BalanceSummary.tsx`; `Frontend/src/components/calendar/EventForm.tsx`; `Frontend/src/components/gallery/MediaUpload.tsx` |
| Inputs | T-014, T-016, T-021, T-022, T-024 |
| Outputs | API-connected UI and cache behavior |
| Done | Requests use Bearer JWT; loading/error/retry states are explicit; no direct DB/provider access |
| Tests | Jest/RTL API-mock tests |

### T-033 — Frontend error/session behavior

| Field | Definition |
|---|---|
| Wave | 5 |
| Objective | Implement token persistence/expiry, invite-context restoration, and standard error presentation. |
| Implements | FR-003, FR-005, FR-006 |
| Authorized files | `Frontend/src/lib/auth-token.ts`; `Frontend/src/lib/api-errors.ts`; `Frontend/src/app/login/page.tsx`; `Frontend/src/app/join/[token]/page.tsx` |
| Inputs | T-032 |
| Outputs | Safe session/error UX |
| Done | Expired JWT clears client token; join context survives auth; 401/403/404 messages are plain language |
| Tests | Jest/RTL |

### T-034 — Full scenario catalog verification

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Execute and record every scenario in `specs/specs.md §8`. |
| Implements | All AC/SC |
| Authorized files | `Frontend/tests/mvp-scenario-catalog.spec.ts`; `Backend/src/test/java/com/onetrip/acceptance/ScenarioCatalogTest.java` |
| Inputs | T-026–T-030 |
| Outputs | Scenario evidence and exceptions list |
| Done | Every scenario is pass/fail with linked test evidence; failures block Wave 7 |
| Tests | Full acceptance suite |

### T-035 — Performance and concurrency validation

| Field | Definition |
|---|---|
| Wave | 6 |
| Objective | Measure API latency, balance calculation, concurrent active users, and gallery listing against NFR thresholds. |
| Implements | NFR-001–003, NFR-007–008 |
| Authorized files | `Backend/src/test/resources/load/mvp-load-plan.md`; `Backend/src/test/java/com/onetrip/performance/PerformanceThresholdTest.java` |
| Inputs | T-021, T-022, T-024, T-034 |
| Outputs | Reproducible performance report |
| Done | Thresholds are measured, not inferred; failures are recorded as blockers |
| Tests | Load/performance runner approved by team |

### T-036 — CI quality and spec gate

| Field | Definition |
|---|---|
| Wave | 7 |
| Objective | Add CI checks for accepted spec, tests, lint, coverage, dependency/secrets scanning, and authorized scope. |
| Implements | NFR-015 and governance gates |
| Authorized files | `.github/workflows/ci.yml`; `.github/workflows/spec-gate.yml`; `.github/workflows/security-scan.yml` |
| Inputs | T-034 |
| Outputs | Blocking CI workflows |
| Done | Draft/unaccepted spec blocks implementation workflows; tests/lint/coverage checks run |
| Tests | CI dry run |

### T-037 — Deployment configuration and health checks

| Field | Definition |
|---|---|
| Wave | 7 |
| Objective | Configure TLS expectations, environment validation, readiness, and deployment health for Railway/Vercel. |
| Implements | NFR-006, NFR-009, NFR-017 |
| Authorized files | `Backend/src/main/java/com/onetrip/config/HealthConfig.java`; `Backend/src/main/resources/application-prod.yml`; `Frontend/next.config.ts`; `Backend/src/test/java/com/onetrip/config/HealthConfigTest.java` |
| Inputs | T-014, T-024 |
| Outputs | Health/readiness and deployment configuration |
| Done | DB/storage dependency status is exposed; missing required environment fails startup safely |
| Tests | Application-context/health tests |

### T-038 — Backup and recovery runbook

| Field | Definition |
|---|---|
| Wave | 7 |
| Objective | Document and verify backup cadence, restore process, deletion request handling, and RPO/RTO evidence. |
| Implements | NFR-011, NFR-018 |
| Authorized files | `specs/runbooks/backup-recovery.md`; `specs/runbooks/data-deletion.md` |
| Inputs | T-001, T-037 |
| Outputs | Operational runbooks |
| Done | Runbooks state <=24 h backup/RPO, <=4 h RTO, and 30-day deletion fulfillment |
| Tests | Human restore/deletion drill evidence |

### T-039 — Security review and threat-model evidence

| Field | Definition |
|---|---|
| Wave | 7 |
| Objective | Review JWT, membership isolation, invite tokens, direct upload, PII, and financial boundaries using the security gate. |
| Implements | NFR-004–006, NFR-018–019 |
| Authorized files | `specs/security/threat-model.md`; `specs/security/security-review-checklist.md` |
| Inputs | T-028, T-029, T-035 |
| Outputs | Threat model and approval evidence |
| Done | STRIDE-style risks have mitigations/tests; security reviewer signs off before release |
| Tests | Security checklist and targeted probes |

### T-040 — Release alerts and operational runbook

| Field | Definition |
|---|---|
| Wave | 7 |
| Objective | Define alerts and response steps for latency, errors, auth failures, storage failures, health, and invariant violations. |
| Implements | Section 11, NFR-009, NFR-016–017 |
| Authorized files | `specs/runbooks/operations.md`; `specs/alerts/one-trip-alerts.md` |
| Inputs | T-025, T-035, T-037 |
| Outputs | Alert thresholds and response procedures |
| Done | Each alert has owner, threshold, detection, mitigation, and escalation path |
| Tests | Alert-rule review and staging trigger |

## Ambiguity protocol

If any task encounters an unspecified status, field, permission, provider policy, timeout, retry count, deletion behavior, or schema decision, it must stop and ask the human. It must not add a default, broaden scope, or modify another task's authorized files.
