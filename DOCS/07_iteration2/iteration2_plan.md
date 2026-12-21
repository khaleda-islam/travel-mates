# OneTrip — Iteration 2 Execution & Workload Distribution (Updated)

**Sprint Window:** Iteration 2 (Nov. 16 – Nov. 29, 2026)  
**Key Checkpoints:** Nov. 21 (Prof. Luiz Parente Progress Report & Live Demo) | Nov. 29 (Final Submission)  
**Methodology:** Specification-Driven Development (SDD) & AI-First Gitflow Workflow  
**Estimation Rule:** 1 Story Point = 1 Ideal Hour of Work *(Target: ~10–12 Ideal Hours/Developer)*

---

## 1. Iteration 2 Backlog & Scope Lock

To guarantee a working, test-verified build by Nov. 29, the team is closing the remaining Iteration 1 carryover tasks and committing to the highest-value Iteration 2 Should-Have stories.

### Phase 1: Iteration 1 Carryover (Priority 0 — Must Complete Before Nov. 21 Demo)

| Task ID   | Story ID       | Task Scope                                                                                       | Points (Hrs) | Assigned Lead                             | Status                                                                        |
| :-------- | :------------- | :----------------------------------------------------------------------------------------------- | :----------- | :---------------------------------------- | :---------------------------------------------------------------------------- |
| **T-008** | **US-005**     | Invite acceptance endpoint `POST /api/v1/trips/join?token=` with atomic member addition          | 5            | **Khaleda Islam** *(DB & Env Lead)*       | **Backend Tests Passing** *(Verify `JoinInvite.test.tsx` & close board item)* |
| **T-011** | **US-008**     | `POST` & `GET /api/v1/trips/{id}/expenses` with integer-cents (`BIGINT`) equal-split calculation | 5            | **Ifeanyi Njoku** *(PBAC / Backend)*      | **Completed** *(21/21 tests passing)*                                         |
| **T-015** | **US-013**     | Mobile-first responsive Day/Week itinerary view with "Add Event" dialog                          | 4            | **Isabella Porras** *(UI/UX Lead)*        | **In Progress** *(Verify `CalendarView.test.tsx` & mobile layout)*            |
| **T-016** | **US-016**     | `MediaService` endpoint `POST /api/v1/trips/{id}/media/sign` for pre-signed S3/Cloudinary URLs   | 4            | **Olamilekan Johnson** *(QA & Docs Lead)* | **To Do** *(Due Nov. 19)*                                                     |
| **T-017** | **US-016/017** | Direct binary client uploader with progress bar and responsive photo gallery lightbox            | 4            | **Olamilekan Johnson** *(QA & Docs Lead)* | **To Do** *(Due Nov. 20)*                                                     |

### Phase 2: Committed Iteration 2 Stories (Priority 1 — Nov. 21 to Nov. 26)

| Story ID   | Story Title / Scope                                                             | MoSCoW          | Points (Hrs) | Assigned Lead                                                                     | Status                                            |
| :--------- | :------------------------------------------------------------------------------ | :-------------- | :----------- | :-------------------------------------------------------------------------------- | :------------------------------------------------ |
| **US-009** | Custom Dollar & Excluded Split Allocations *(extends T-011 expense engine)*     | **Should Have** | 8            | **Mohammed Patel** *(Backend Lead)*                                               | **To Do**                                         |
| **US-011** | Simplified Balance Cards ("Owes / Is owed / Settled" Plain Language UI)         | **Should Have** | 5            | **Fatimah Rana** *(Scrum Master)*                                                 | **To Do**                                         |
| **US-012** | Informational Greedy Settle-Up Engine ($O(N \log N)$ min-cash-flow algorithm)   | **Should Have** | 9            | **Ifeanyi Njoku** *(Backend + UI wiring)* + **Fatimah Rana** *(Modal/Jest tests)* | **Backend + Budget UI Done** *(Needs Jest tests)* |
| **US-014** | Atomic Event-Cost Linking (Simultaneous Calendar Event + Expense Ledger entry)  | **Should Have** | 7            | **Khaleda Islam** *(DB & Env Lead)*                                               | **Backend implementation and focused tests complete; Frontend acceptance pending; confirm full UI coverage under T-024.** |
| **US-015** | Mobile-Optimized Daily Agenda View + WCAG AA Accessibility & Search/Filter Pass | **Should Have** | 6            | **Isabella Porras** *(UI/UX Lead)*                                                | **To Do**                                         |

### Explicitly Deferred / Out of Scope (Do Not Build)

- **US-006 (Guided Onboarding Walkthrough):** Deferred to avoid UI bloat; existing forms use clear inline labels.
- **US-018, US-019, US-020, US-021:** Could-Have / Won't-Have features remain out of scope for Nov. 29.
- **Native Mobile App:** Justified via responsive mobile-web strategy (`US-015` + WCAG touch targets).

---

## 2. Individual Task Breakdown & Capacity Allocation

*Individual Target: **10–13 Ideal Hours per Developer** (Includes implementation + JUnit 5 / Jest test cases)*

### Ifeanyi Njoku — Project Board & Workload Coordinator (PBAC)

- [x] **T-011 (US-008 — Carryover):** Completed `POST` & `GET /api/v1/trips/{id}/expenses` with `BIGINT` integer-cents equal-split logic + `ExpenseServiceTest` (10) & `ExpenseControllerTest` (11) *(5 hrs — Completed Nov. 16)*
- [x] **T-018 (US-012 — Backend + Budget UI):** Implemented $O(N \log N)$ greedy settle-up endpoint `GET /api/v1/trips/{id}/settlements` (`SettlementServiceTest` & `SettlementControllerTest`), fixed `budget/page.tsx` `POST /expenses` payload & payer names, wired Suggested Settlements card, and widened desktop layout (`max-w-lg` -> `max-w-6xl`) *(4 hrs — Completed Nov. 16)*
- [x] **T-BOARD (Coordination):** Audit Iteration 1 JUnit/Jest test coverage before Nov. 21 demo and manage PR merges (`T-013`, `feature/US-008-expenses`, `feature/US-012-settlements`) into `develop` *(2 hrs)*  
  *Total Assigned:* **11 hrs** *(9 hrs completed, 2 hrs remaining)*

### Fatimah Rana — Scrum Master / Backlog Lead

- [ ] **T-019 (US-011 — Frontend):** Replace raw `OWED`/`OWES`/`SETTLED` status strings in `budget/page.tsx` with plain-language Simplified Balance Cards + Jest component tests *(5 hrs)*
- [ ] **T-020 (US-012 — Frontend Tests / Modal):** Review the Suggested Settlements card already wired on `budget/page.tsx` (convert to modal if preferred) and add Jest component tests (`BudgetPage.test.tsx`) *(3 hrs)*
- [ ] **T-DOCS-1 (Luminate User Stories Doc):** Compile final User Stories & Acceptance Test Results matrix for Nov. 21 demo and Nov. 29 archive *(3 hrs)*  
  *Total Assigned:* **11 hrs**

### Khaleda Islam — Database & Environment Lead

- [x] **T-008 (US-005 — Carryover):** Invite acceptance endpoint `POST /api/v1/trips/join?token=` (`InviteJoinServiceTest` & `InviteJoinControllerTest` passing on `develop` — confirm `JoinInvite.test.tsx` & close board card) *(5 hrs — Backend Verified)*
- [ ] **T-021 (US-014 — Backend):** Implement `@Transactional` atomic event-cost creation endpoint `POST /api/v1/trips/{id}/events-with-expense` + JUnit rollback test *(7 hrs; implementation and focused tests complete—14 tests passed; commit/PR pending)*  
  *Total Assigned:* **12 hrs** *(5 hrs backend verified, 7 hrs remaining)*

### Mohammed Patel — Backend / API Technical Lead

- [ ] **T-022 (US-009 — Backend):** Extend `ExpenseService` & `CreateExpenseRequest` to support custom dollar amounts and excluded members while preserving the zero-sum invariant + JUnit tests *(8 hrs)*
- [ ] **T-023 (Complexity Upgrade):** Add query-parameter search and date/amount sorting on `GET /api/v1/trips/{id}/expenses` and `/events` *(4 hrs)*  
  *Total Assigned:* **12 hrs**

### Isabella Porras — UI/UX & Prototype Lead

- [x] **T-015 (US-013 — Carryover):** Verify `npx jest src/features/calendar/CalendarView.test.tsx` passes and confirm responsive Day/Week itinerary view + "Add Event" dialog *(4 hrs — Due Nov. 19)*
- [ ] **T-024 (US-015 — Frontend):** Build Mobile-Optimized Daily Agenda view + Atomic Event-Cost toggle inside the "Add Event" modal *(5 hrs)*
- [ ] **T-025 (Complexity Upgrade):** Run WCAG AA accessibility pass across forms, modals, and lightbox (ARIA labels, keyboard focus trap, 44px mobile touch targets) *(3 hrs)*  
  *Total Assigned:* **12 hrs**

### Olamilekan Johnson — QA & Technical Documentation Lead

- [x] **T-016 (US-016 — Carryover):** Implement `MediaService` & `MediaController` pre-signed S3/Cloudinary URL endpoint `POST /api/v1/trips/{id}/media/sign` + JUnit tests *(4 hrs — Due Nov. 19)*
- [ ] **T-017 (US-016/017 — Carryover):** Build direct binary uploader with progress indicator and responsive photo gallery lightbox (`Frontend/src/app/trips/[tripId]/photos/`) + Jest tests *(4 hrs — Due Nov. 20)*
- [ ] **T-DOCS-2 (E2E QA & Technical Docs):** Execute full end-to-end acceptance test pass (Nov. 27–28) and finalize technical architecture documentation for Nov. 29 submission *(4 hrs)*  
  *Total Assigned:* **12 hrs**

---

## 3. Execution & Test-Coverage Matrix (Nov. 21 Demo Checklist)

Prof. Parente requires passing automated tests for every story marked complete. Each owner must confirm their test files before **Thursday, Nov. 20 at 8:00 PM**:

| Story ID         | Feature                      | Owner             | Branch Name                  | Automated Test File (JUnit 5 / Jest)                                                      | Demo Status              |
| :--------------- | :--------------------------- | :---------------- | :--------------------------- | :---------------------------------------------------------------------------------------- | :----------------------- |
| **US-001 / 002** | Auth & JWT Login             | Isabella          | `main` *(Merged)*            | `AuthControllerTest.java` / `AuthForm.test.tsx`                                           | **Ready**                |
| **US-003 / 007** | Trip Workspace & Auth Guard  | Ifeanyi           | `main` *(Merged)*            | `WorkspaceSecurityServiceTest.java` / `TripControllerTest.java`                           | **Ready**                |
| **US-004 / 005** | Invite Links & Join Flow     | Khaleda           | `develop` *(Verify)*         | `InviteServiceTest.java` / `InviteJoinServiceTest.java` / `InviteJoinControllerTest.java` | **Verify Frontend Test** |
| **US-008 / 010** | Equal-Split Expense & Ledger | Ifeanyi           | `feature/US-008-expenses`    | `ExpenseServiceTest.java` / `ExpenseControllerTest.java` / `BalanceServiceTest.java`      | **Ready**                |
| **US-012**       | Greedy Settle-Up Engine      | Ifeanyi / Fatimah | `feature/US-012-settlements` | `SettlementServiceTest.java` / `SettlementControllerTest.java` *(+ Jest TBD)*             | **Backend + UI Ready**   |
| **US-013**       | Calendar & Responsive Grid   | Isabella          | `develop` *(Verify)*         | `CalendarView.test.tsx` / `CalendarControllerTest.java`                                   | **In Progress**          |
| **US-016 / 017** | Cloud Upload & Lightbox      | Olamilekan        | `feature/US-016-media`       | `MediaServiceTest.java` / `Gallery.test.tsx`                                              | **To Do**                |

---

## 4. Two-Step Sprint Rules (Nov. 16 – Nov. 29)

1. **Nov. 16 – Nov. 20 (Finish Carryover US and Tasks):** Any team member with a carryover task (`T-008`, `T-011`, `T-015`, `T-016`, `T-017`) should start immediately. Once finished, create a pull request and merge into `develop` only after automated tests pass.
2. **One Story / One Branch / Spec-First:** Prompt Cursor/Copilot against the exact `/specs/US-xxx.md` file on a dedicated `feature/US-xxx-<slug>` branch. Open a PR into `develop` as soon as tests pass so `develop` stays deployable on Vercel/Railway at all times.