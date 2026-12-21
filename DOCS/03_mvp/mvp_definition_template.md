# MVP Definition

## Overview

An MVP (Minimum Viable Product) is the smallest set of features that delivers core value to your users and validates your product concept. This document categorizes your user stories from `user_stories.md` into five categories based on their importance and necessity for launch, then defines your MVP as the Must-Haves exclusively. The MVP represents the product you will deliver in your initial release or sprint iteration.

---

## User Story Categorization

### Must-Haves

User stories in this category are absolutely essential for the product to be usable and valuable. Without these stories, the product cannot fulfill its core purpose or solve the primary problem it is designed to address. Must-Haves represent the minimum functionality required to launch the MVP. All stories in this category must be implemented for the initial release.

| User Story | Justification |
|---|---|
| **US-001: User Account Creation & Authentication** | Every trip, expense, and photo must be tied to a real person. Without accounts, balances cannot be attributed to anyone and trips cannot be kept private (US-007). |
| **US-002: Log In to an Existing Account** | Trip Members check the app in short, sporadic bursts during the trip. Without a lightweight return path and persistent sessions they drop off, and the shared ledger goes stale. |
| **US-003: Create a Trip Workspace** | The trip is the single object that the budget, calendar, and gallery all attach to. Without it there is no shared "single source of truth" and no product. |
| **US-004: Invite Group Member to a Trip Workspace** | The product only delivers value when the whole group is in the same space. Getting everyone to join quickly is the Trip Organizer's biggest adoption hurdle. |
| **US-005: Join a Trip Via Invite Link** | The receiving side of US-004. Browser-based joining with no app download is the core adoption path for members who did not seek out the app themselves, including Non-Technical Attendees. |
| **US-007: Keep Trip Private to Invited Members Only** | Trips hold personal spending and photos, and the proposal commits to private-by-default. Access control has to be built into the foundation, not retrofitted later. |
| **US-008: Log a Shared Expense** | Budgeting is our primary feature. The conflict identified in the Problem Statement (45% of group travelers) comes from having no shared record of who paid for what. In the MVP, each expense is split evenly across all trip members by default. |
| **US-010: View Running Balance** | Delivers the core promise of "instantly see who owes what," replacing the manual reconciliation that causes money disputes on group trips. Balances are calculated from the default even split. |
| **US-013: Add an Event to the Shared Calendar** | The shared calendar is our second core feature. Without it, planning stays in the group chat and the product becomes just another expense splitter. In the MVP, an event's cost is logged separately in the Budget tab. |
| **US-016: Upload Trip Photos and Videos** | The gallery is our third core feature and solves the quality loss and scattering of media shared through group chats. |
| **US-017: Browse the Shared Photo Gallery** | Uploaded media has no value unless every member can easily view and download it. |

---

### Should-Haves

User stories in this category add significant value and improve the user experience, but the product can still function without them. Should-Haves are features you plan to include in an early release after the MVP — likely in the first or second post-launch update. They represent high-priority functionality that enhances the core product but is not essential for initial launch.

| User Story | Value & Timeline |
|---|---|
| **US-006: Guided Tutorial for Low-Tech Comfort** | Adds a guided join flow and a one-line orientation for each tab, strengthening our cross-generational usability differentiator. The MVP join flow (US-005) already works in the browser, and the mobile-first, plain-language interface requirements (FR-021 to FR-024, NR-013) apply to every MVP screen, so the product is usable without it. v1.1 – Post-launch. |
| **US-009: Split an Expense Evenly or by Custom Amount** | Lets members uncheck people or enter custom amounts when not everyone took part in an expense. The MVP already records every expense and splits it evenly across the group (US-008, US-010), which covers the most common case. v1.1 – Post-launch. |
| **US-011: Simplified Balance Summary** | Presents balances as plain-language "Owes / Owed" cards for Non-Technical Attendees. The MVP running balance (US-010) already shows each member their net standing; this layers a simpler presentation on the same data. v1.1 – Post-launch. |
| **US-012: Settle Up at End of Trip** | Computes the minimum set of payments to zero out balances. It is only needed at the end of a trip and is our largest story, so it follows the MVP but must ship before early users' first trips conclude. v1.1 – Post-launch. |
| **US-014: Log an Event and Its Cost Together** | Links a calendar event and its expense in one submission, our main integration differentiator. The MVP delivers both features separately in the same trip workspace; linking them depends on US-009's split selection. v1.1 – Post-launch, after US-009. |
| **US-015: View Upcoming Trip Plans** | Adds a day-by-day agenda that is easier to scan on a phone. The MVP calendar (US-013) already shows every event chronologically to all members, so this is a presentation refinement. v1.2 – After user feedback. |

---

### Nice-To-Haves

User stories in this category would be delightful additions but are not necessary for core functionality or for the product's success. Nice-To-Haves are lower-priority features that may be implemented if time and resources permit, typically in later releases.

| User Story |
|---|
| **US-018: View Recent Trip Activity Feed** |
| **US-019: Comment on a Calendar Event or Photo** |

---

### May-Haves

User stories in this category are speculative or exploratory features that you have considered but have not committed to building. May-Haves represent ideas for future versions or experimental features that depend on market feedback or technical feasibility.

| User Story | Tentative Status |
|---|---|
| **US-020 (proposed): Offline Expense Logging with Later Sync** | Depends on technical feasibility. Travelers often lack connectivity, but resolving sync conflicts on a shared ledger is complex. |
| **US-021 (proposed): View-Only Guest Access Without an Account** | Pending security review and user feedback. Would lower the barrier for Non-Technical Attendees but conflicts with the private-by-default model (US-007). |
| **US-022 (proposed): Settle-Up Links to Payment Apps** | Requires third-party API. Would open a payment app with the amount pre-filled; excluded from v1 because settle-up stays advisory only (NR-021). |

---

### Out of Scope

User stories in this category are explicitly out of scope for your project. Explicitly listing out-of-scope items helps manage stakeholder expectations.

| Title or User Story | Reason Out of Scope |
|---|---|
| Email-scanning or auto-import of reservations (TripIt-style) | Adds complexity that contradicts our simplicity principle; already well served by TripIt for frequent travelers. |
| Native iOS/Android apps | The product is a mobile-first web app; native development is outside the resources and scope of this project. |
| Currency conversion | Requires an exchange-rate service and adds cognitive load; v1 targets single-currency trips. |
| Receipt OCR | A power-user feature (Splitwise Pro) that works against our three-simple-actions design and requires a third-party or ML service. |
| Advanced financial reporting | Does not serve our target personas; the running balance (US-010) covers the core need. |
| Automatic booking, in-app payments, or bank integrations | Introduces payment-processing and compliance obligations outside our core domain; financial features remain informational (NR-021). |
| Public or discoverable trip content | Contradicts our privacy commitment; trips are visible only to invited members (US-007). |
| AI-generated itineraries or recommendation engines | Outside our mission of coordinating the group's own plans, and adds the feature breadth we deliberately avoid. |

---

## MVP Definition

Your Minimum Viable Product consists of all Must-Have user stories categorized above, implemented in the priority order defined in the MVP Implementation Plan section below. The MVP is complete when all Must-Have stories have been implemented and tested. No Must-Have story should be deferred to post-launch unless there is an explicit business decision to do so.

**MVP User Stories:** US-001, US-002, US-003, US-004, US-005, US-007, US-008, US-010, US-013, US-016, US-017

**MVP Scope:** The MVP delivers a private, mobile-first web workspace that a Trip Organizer can create and share by link, where every invited member can log shared expenses (split evenly across the group), see a running balance of who owes whom, add plans to a shared calendar, and upload and view photos in one shared gallery. It addresses the fragmentation and money-conflict problem from our Problem Statement by replacing the group chat, spreadsheet, expense app, and photo album with one source of truth for the trip. Its core value is validating that a single trip workspace with three deliberately simple features is enough for a group to plan, pay for, and remember a trip, before custom splits, event-cost linking, and settle-up are added in v1.1.

**MVP Target Release Date:** To be confirmed by the team — align with the course's final project deadline.

---

## MVP Implementation Plan

| Priority | User Story | Depends On | Relates To |
|---|---|---|---|
| 1 | US-001: User Account Creation & Authentication | None | US-002 |
| 2 | US-002: Log In to an Existing Account | US-001 | US-005 |
| 3 | US-003: Create a Trip Workspace | US-001, US-002 | US-004, US-007 |
| 4 | US-007: Keep Trip Private to Invited Members Only | US-003 | US-004, US-005 |
| 5 | US-004: Invite Group Member to a Trip Workspace | US-003, US-007 | US-005 |
| 6 | US-005: Join a Trip Via Invite Link | US-002, US-004 | None |
| 7 | US-008: Log a Shared Expense | US-003, US-007 | US-013, US-016 |
| 8 | US-010: View Running Balance | US-008 | None |
| 9 | US-013: Add an Event to the Shared Calendar | US-003, US-007 | US-008, US-016 |
| 10 | US-016: Upload Trip Photos and Videos | US-003, US-007 | US-008, US-013 |
| 11 | US-017: Browse the Shared Photo Gallery | US-016 | None |