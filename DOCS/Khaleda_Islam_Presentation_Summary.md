# OneTrip: Individual Work Summary

**Presenter:** Khaleda Islam
**Team:** Team 6 (COMP 313)
**Role:** Database & Environment Lead

---

## 1. About the Project (in brief)

OneTrip is a web app that lets a group plan a trip in one shared, private workspace. Members join by invite link, share a calendar, log shared expenses, and see who owes whom. My part covers how people get **into** a trip (invite and join) and how an **event and its cost** are saved together safely.

---

## 2. Tools and Technology

### Backend
| Technology | Used for |
|---|---|
| **Java 21 + Spring Boot 3.3.4** | REST API (`/api/v1`), built with the Maven wrapper |
| **Spring Security + JWT** | Stateless login; the user is identified from the token on every request |
| **Spring Data JPA (Hibernate)** | Entities and repositories |
| **MySQL 8.4** (Docker) | Database; money stored as integer cents (`BIGINT`) |
| **Bean Validation** | Request checks with plain-language error messages |
| **JUnit 5, Mockito, MockMvc, H2** | Backend tests that run without MySQL |

### Frontend
| Technology | Used for |
|---|---|
| **Next.js 16 + React 19 + TypeScript** | Pages and components |
| **Tailwind CSS 4** | Mobile-first styling |
| **TanStack Query + Axios** | API calls, caching, refreshing data after changes |
| **Jest + React Testing Library** | Frontend tests |

### Environment and process
- **Docker Desktop**: local MySQL and **Mailpit** (catches verification emails)
- **Deployment**: Vercel (frontend) and Northflank (backend + database)
- **Spring Boot + Maven, Gitflow, spec-driven development**: user story, requirement and task IDs (US / FR / AC / T)
- **AI agent configuration**: Claude Code and Copilot skills and prompts built from the project documents

---

## 3. My Work Items

| Task | Story | What I built | Status |
|---|---|---|---|
| **T-ENV-2** | n/a | Analysed the project docs and created project-specific AI agent prompts and skills (`.claude/`, `.github/`) | Done |
| **T-007** | **US-004** Invite link generation | Secure invite token and `POST /api/v1/trips/{id}/invites` | Done |
| **T-008** | **US-005** Join via invite link | Invite preview and join endpoints, with atomic member addition | Done (finished in Iteration 2) |
| **T-021** | **US-014** Atomic event and cost creation | `POST /api/v1/trips/{id}/events-with-expense`, all-or-nothing, with a rollback test | Backend complete and tested; see note below |
| **Report** | n/a | ERD, Deployment diagram, Administrator Manual | Done |

### US-004: Invite link generation
- Only the trip **organizer** can create or revoke a link.
- The token is 32 random bytes (`SecureRandom`), and only its **SHA-256 hash** is stored, so a database leak cannot expose working links.
- Links expire after **7 days**. Creating a new link revokes the old one, so only one is ever active.

### US-005: Join a trip
- Visitors can **preview** the trip (name, destination, dates) before logging in.
- Joining needs a login. It is **idempotent** (joining twice is safe), and a removed member is blocked.
- A database unique constraint handles two people joining at the same moment without duplicates.
- The invite context survives sign-up, email verification and login.

### US-014: Atomic event and cost creation
- The calendar event, the expense and its split rows are saved in **one `@Transactional` operation**. If any step fails, everything rolls back.
- Money is `long` cents. The equal split gives the leftover cents to the payer, so shares always add up exactly.
- An **idempotency key** makes network retries safe, with no duplicate expenses.
- The trip row is locked during the save to prevent concurrent changes.
- **Rollback proof:** an integration test forces a failure while saving the splits and checks that the event and expense are rolled back too.

> **Note on status:** the iteration plan says US-014's commit/PR was still pending when it was written. The final report marks the story as done. Confirm the final merge status before the presentation.

---

## 4. Testing

- Backend: `InviteServiceTest`, `InviteControllerTest`, `InviteJoinServiceTest`, `InviteJoinControllerTest`, `EventCostServiceTest`, `EventCostTransactionIntegrationTest`, `CalendarControllerTest`
- Frontend: `InvitePanel.test.tsx`, `JoinInvite.test.tsx`, `CalendarView.test.tsx`
- Backend tests run on H2, so the full suite works with `./mvnw test`.

---

## 5. Closing Speech

> Thank you, Professor.
>
> My role on the OneTrip team was Database and Environment Lead. I worked on three connected pieces. First, I built the invite link feature, so a trip organizer can securely share a trip with friends. Second, I built the join flow, so a friend can preview the trip and join with one click, even if they join twice or at the same moment as someone else. Third, I built atomic event and cost creation, so a calendar event and its shared expense are saved together or not at all.
>

> I also set up the local environment with Docker, MySQL and Mailpit. I contributed the ERD, deployment diagram and administrator manual to our final report.
>
> Beyond the code, this project taught me a lot. I learned how to work as part of a team: sharing tasks, 
 and working in small steps through Gitflow and pull requests. I learned spec-driven development, where we write the requirements and acceptance criteria first and then build and test against them, so the code matches what we intended. I also learned agentic development. I built project-specific skills and prompts for AI tools like Claude Code and Copilot, so the AI follows our specifications and rules. I learned that AI is most useful when it is given clear specs and guardrails, and that a human still has to review, test and decide. Thank you.