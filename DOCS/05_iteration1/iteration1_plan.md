# OneTrip — Iteration 1 Planning & Workload Allocation

**Sprint Window:** Iteration 1 (Weeks 4–7) | **Formal Milestone Due:** October 25, 2026  
**Methodology:** Specification-Driven Development (SDD) & AI-First Gitflow Workflow  
**Estimation Rule:** 1 Story Point = 1 Ideal Hour of Work

---

## 1. Backlog & MoSCoW Prioritization

### Iteration 1 Backlog: Core MVP (Must Haves)

*Committed Points for Iteration 1: **72 Story Points (72 Ideal Working Hours)****

| Story ID   | Story Title / Scope                                       | MoSCoW        | Points (Hours) | Assigned Lead                       |
| :--------- | :-------------------------------------------------------- | :------------ | :------------- | :---------------------------------- |
| **US-001** | User Account Creation & BCrypt Authentication             | **Must Have** | 8              | Fatimah Rana                        |
| **US-002** | Log In & Stateless JWT Session Persistence                | **Must Have** | 5              | Fatimah Rana                        |
| **US-003** | Create Central Trip Workspace                             | **Must Have** | 5              | Ifeanyi Njoku / Isabella Porras     |
| **US-004** | Trip Organizer Invite Link Generation                     | **Must Have** | 6              | Khaleda Islam                       |
| **US-005** | Streamlined Join Trip Flow via Token Link                 | **Must Have** | 6              | Khaleda Islam / Isabella Porras     |
| **US-007** | Private-by-Default Workspace Access Control               | **Must Have** | 6              | Ifeanyi Njoku                       |
| **US-008** | Shared Expense Logging (Equal Split Default)              | **Must Have** | 8              | Mohammed Patel / Olamilekan Johnson |
| **US-010** | Running Net Balance Calculation (Zero-Sum Ledger)         | **Must Have** | 6              | Mohammed Patel / Olamilekan Johnson |
| **US-013** | Chronological Calendar Activity Scheduling                | **Must Have** | 7              | Isabella Porras                     |
| **US-016** | Cloud Media Upload (Direct S3/Cloudinary Pre-signed URLs) | **Must Have** | 9              | Olamilekan Johnson                  |
| **US-017** | Shared Photo Gallery Responsive Grid & Lightbox           | **Must Have** | 6              | Olamilekan Johnson                  |

### Deferred Backlog: Post-MVP & Future Enhancements

| Story ID   | Description                                                     | MoSCoW      | Points | Target Release          |
| :--------- | :-------------------------------------------------------------- | :---------- | :----- | :---------------------- |
| **US-006** | Guided Onboarding Walkthrough for Low-Tech Users                | Should Have | 5      | Iteration 2 (Release 2) |
| **US-009** | Custom Dollar & Excluded Split Allocations                      | Should Have | 8      | Iteration 2 (Release 2) |
| **US-011** | Simplified Balance Cards ("Owes / Owed" Plain Language)         | Should Have | 5      | Iteration 2 (Release 2) |
| **US-012** | Informational Greedy Settle-Up Engine ($O(N \log N)$ algorithm) | Should Have | 9      | Iteration 2 (Release 2) |
| **US-014** | Atomic Event-Cost Linking (Simultaneous Calendar + Budget)      | Should Have | 7      | Iteration 2 (Release 2) |
| **US-015** | Mobile-Optimized Daily Agenda View                              | Should Have | 6      | Iteration 2 (Release 2) |
| **US-018** | Workspace Activity Audit Feed                                   | Could Have  | 6      | Release 3 (Polish)      |
| **US-019** | Contextual Coordination Comments (300 char max)                 | Could Have  | 7      | Release 3 (Polish)      |
| **US-020** | Offline Expense Local Caching & Sync                            | Won't Have  | 12     | Out of Scope / V2       |
| **US-021** | View-Only Temporary Guest Links                                 | Won't Have  | 8      | Out of Scope / V2       |

---

## 2. Iteration 1 Task Breakdown & Individual Capacity Allocation

*Individual Capacity Target: **12 Ideal Hours per Developer** (Total = 72 Hours)*

### Fatimah Rana — Scrum Master / Backlog Lead

- [x] **T-001 (US-001):** Implement Spring Security filter chain, BCrypt password hashing, and endpoint `POST /api/v1/auth/register` *(4 hrs)*
- [x] **T-002 (US-002):** Implement `POST /api/v1/auth/login` issuing stateless JWT Bearer tokens with expiration headers *(4 hrs)*
- [x] **T-003 (US-001/002):** Build Next.js responsive registration and login forms with client-side validation *(4 hrs)*  
  *Total Assigned:* **12 hrs**

### Ifeanyi Njoku — Project Board & Workload Coordinator

- [x] **T-ENV-1 (SDD Setup):** Install SDD skill into `.copilot` or `.claude`, run project `/docs` through the skill to generate the `/specs` directory, commit and push to GitHub *(3 hrs)*
- [x] **T-004 (US-003):** Implement `Trip` JPA entity, repository, and REST endpoints `POST /api/v1/trips` & `GET /api/v1/trips` *(4 hrs)*
- [x] **T-006 (US-007):** Implement Spring Security workspace authorization filter enforcing private-by-default tenant isolation *(5 hrs)*  
  *Total Assigned:* **12 hrs**

### Khaleda Islam — Database & Environment Lead

- [x] **T-ENV-2 (AI Agent Config):** Run in-depth documentation analysis via Copilot / Claude Code to generate and commit project-optimized agent prompts and custom skills into `.copilot`/`.claude` *(3 hrs)*
- [x] **T-007 (US-004):** Implement secure invitation token generation in `TripService` and `POST /api/v1/trips/{id}/invites` *(4 hrs)*
- [x] **T-008 (US-005):** Build invite acceptance endpoint `POST /api/v1/trips/join?token=` with atomic member addition *(5 hrs)*  
  *Total Assigned:* **12 hrs**

### Mohammed Patel — Backend / API Technical Lead

- [x] **T-010 (US-008):** Design `Expense` and `ExpenseSplit` entities using integer-cents (`BIGINT`) storage *(3 hrs)*
- [x] **T-011 (US-008):** Build `POST /api/v1/trips/{id}/expenses` with default equal-split calculation *(5 hrs)*
- [x] **T-012 (US-010):** Implement running net balance recalculation service maintaining zero-sum ledger verification *(4 hrs)*  
  *Total Assigned:* **12 hrs**

### Isabella Porras — UI/UX & Prototype Lead

- [x] **T-005 (US-003/005):** Build Next.js "Create Workspace" modal, trip list dashboard shell, and invite landing page *(4 hrs)*
- [x] **T-014 (US-013):** Build `CalendarEvent` domain entity, repository, and `POST /api/v1/trips/{id}/events` with date bounds check *(4 hrs)*
- [x] **T-015 (US-013):** Build mobile-first responsive Day/Week itinerary view with "Add Event" dialog *(4 hrs)*  
  *Total Assigned:* **12 hrs**

### Olamilekan Johnson — QA & Technical Documentation Lead

- [x] **T-013 (US-008/010):** Build responsive Next.js Expense Logging modal and dynamic Trip Ledger balance summary *(4 hrs)*
- [x] **T-016 (US-016):** Implement `MediaService` endpoint `POST /api/v1/trips/{id}/media/sign` for pre-signed cloud storage URLs *(4 hrs)*
- [ ] **T-017 (US-016/017):** Build direct binary client uploader with progress tracking and responsive photo gallery grid *(4 hrs)*  
  *Total Assigned:* **12 hrs**

---

## 3. SDD & AI-First Implementation Protocol (Course Requirements)

All team members must adhere to the following workflow when developing assigned tasks:

1. **Prerequisite Setup Verification:**

   - Ensure `.copilot` or `.claude` directory and the generated `/specs` directory are pulled locally.
   - Verify access to the optimized project-specific skills and agents before issuing prompts.
1. **One Story at a Time Rule:**

   - Never prompt your AI coding agent to implement multiple user stories or unrelated tasks simultaneously.
   - Instruct the agent to reference the exact story specification in `/specs` (e.g., `specs/US-008.md`), complete the corresponding code changes, and pause for inspection.
1. **Mandatory Gitflow Workflow:**

   - **Main branch (`main`):** Production-ready, stable milestone releases.
   - **Development branch (`develop`):** Integration branch for active iteration code.
   - **Feature branches (`feature/US-xxx-<title>`):** Branch off `develop` for each user story.
   - Merge feature branches into `develop` via pull request only after unit/integration tests pass and the story is manually validated.
1. **Validation & Testing Loop:**

   - Inspect all AI-generated code against project architectural patterns (e.g., integer-cents currency storage, JWT bearer filter rules).
   - Write and execute automated unit tests (JUnit 5 for Spring Boot, Jest for Next.js) before merging.

---

## 4. High-Level Release Plan

- **Release 1 (Target: October 25 / Iteration 1 Milestone):**
    - **Scope:** 11 Must-Have user stories (`US-001`–`US-005`, `US-007`, `US-008`, `US-010`, `US-013`, `US-016`, `US-017`).
    - **Deliverable:** Working end-to-end trip workspace featuring authentication, private invite links, equal-split expense logging, running balance ledger, basic calendar scheduling, and cloud photo uploads built via the SDD pipeline.
- **Release 2 (Target: Iteration 2 / Week 11):**
    - **Scope:** 6 Should-Have stories (`US-006`, `US-009`, `US-011`, `US-012`, `US-014`, `US-015`).
    - **Deliverable:** Unequal/custom splits, $O(N \log N)$ debt settlement minimization, atomic event-cost creation, glanceable balance cards, and guided onboarding for non-technical users.
- **Release 3 (Target: Weeks 12–14 / Final Capstone Showcase):**
    - **Scope:** Polish & secondary features (`US-018` Activity Stream, `US-019` Comments), automated CI/CD pipeline hardening, and performance audit (sub-800ms API response time, WCAG AA compliance).

---

## 5. Friday In-Class Demonstration & Questions (For Prof)

### What to Demonstrate in Class:

- [x] GitHub repository containing the committed `/specs` directory and `.copilot` / `.claude` agent configurations.
- [x] GitHub Project Board populated with MoSCoW-prioritized stories and 12-hour per developer allocations.
- [x] Gitflow branch setup (`main`, `develop`) and localized dev environments.