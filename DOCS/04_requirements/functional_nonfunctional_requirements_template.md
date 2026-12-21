# Functional and Non-Functional Requirements Document

## Overview

Functional and Non-Functional Requirements are the detailed technical and operational specifications that guide design, development, and testing. While user stories describe *what* users want to accomplish and *why*, functional and non-functional requirements specify *how* the system must behave and perform. This document translates your user stories into concrete, measurable requirements that developers and QA engineers can implement and test.

---

## Functional Requirements

Functional requirements describe *what* the system must do. They specify features, capabilities, user interactions, data processing, and business logic. Every functional requirement should be traceable to one or more user stories and should articulate a specific, observable behavior of the system.

### **Feature Area 1: Authentication and Trip Access Management** 

Brief description: This area manages account creation, secure login, session continuity, invite-based onboarding, and private trip access control. 

| ID | Requirement | Related User Stories | Acceptance Conditions |
| ----- | ----- | ----- | ----- |
| FR-001 | The system shall allow new users to register using email and password.  | US-001  | Registration succeeds only with valid email format and a password meeting defined policy; duplicate email is rejected with a login prompt.  |
| FR-002 | The system shall verify account ownership through email verification before full access is granted.  | US-001  | A verification link is sent; account status changes to verified only after successful link confirmation.  |
| FR-003 | The system shall authenticate returning users and restore active sessions.  | US-002  | Successful login redirects to trip list or invite-targeted trip; failed login shows plain-language recovery guidance; session persists for configured period.  |
| FR-004 | The system shall allow Trip Organizers to create invite links and send trip invitations by email.  | US-004  | Organizers can generate, regenerate, and revoke links; multiple email invites can be issued in one action; pending vs joined state is visible.  |
| FR-005 | The system shall support invite-link joining with streamlined auth flow.  | US-005, US-006  | Valid links open browser join screen; unauthenticated users complete login/signup then auto-redirect to the trip; invalid/expired links show clear remediation.  |
| FR-006 | The system shall enforce private-by-default trip access with membership checks.  | US-007  | Only invited/approved members can view trip data; removed members lose access immediately; direct URL access without authorization is denied.  |

---

### **Feature Area 2: Budgeting and Expense Splitting** 

Brief description: This area captures shared costs, supports fair split modes, computes balances, and provides settlement guidance. 

| ID | Requirement | Related User Stories | Acceptance Conditions |
| ----- | ----- | ----- | ----- |
| FR-007 | The system shall allow members to create expense entries with amount, description, date, payer, and participants.  | US-008  | Required fields must be present; expense appears in trip ledger immediately after save.  |
| FR-008 | The system shall support even split and custom split for each expense.  | US-009  | Even split is default; custom split accepted only when participant totals equal expense total; inconsistent entries are blocked with clear error.  |
| FR-009 | The system shall compute and display running net balances for each member.  | US-010  | Balance updates after create/update/delete expense; aggregate net across members equals zero at all times.  |
| FR-010 | The system shall present simplified plain-language balance cards.  | US-011  | Each member card shows Owes or Owed amount; no accounting jargon; selecting a card opens itemized contribution history.  |
| FR-011 | The system shall generate optimized settlement recommendations to minimize payment count.  | US-012  | Output provides payer, receiver, and amount steps; recommendation count is at most N-1 for N members with non-zero balances.  |
| FR-012 | The system shall allow users to mark recommended settlements as settled and recalculate remaining balances.  | US-012  | Marking a transfer settled updates outstanding totals and remaining settlement list without altering historical expense records.  |

---

### **Feature Area 3: Shared Itinerary Calendar** 

Brief description: This area enables group scheduling and links itinerary actions with trip finance context. 

| ID | Requirement | Related User Stories | Acceptance Conditions |
| ----- | ----- | ----- | ----- |
| FR-013 | The system shall allow members to add events with title, date, time, and optional location/notes.   | US-013  | Events must include title and valid date/time; event displays for all members in chronological order.  |
| FR-014 | The system shall validate event dates against trip date boundaries when boundaries are defined.  | US-013  | Out-of-range events are blocked with clear messages; in-range events save successfully.  |
| FR-015 | The system shall provide a daily chronological upcoming-plans view.  | US-015  | Events are grouped by day and ordered by start time; days with no events show No scheduled activities state.  |
| FR-016 | The system shall support atomic creation of an event and linked expense in one flow.  | US-014  | When Log Cost is enabled, event and expense are both saved or both rolled back on failure; event shows linked cost reference.  |

---

**Feature Area 4: Shared Photo Gallery and Lightweight Coordination**   
Brief description: This area supports collaborative media sharing, activity awareness, and contextual comments. 

| ID | Requirement | Related User Stories | Acceptance Conditions |
| ----- | ----- | ----- | ----- |
| FR-017 | The system shall support uploading multiple photos/videos to a trip gallery.    | US-016   | Accepted formats include JPEG, PNG, and MP4; per-file limits are enforced; upload progress is shown.  |
| FR-018 | The system shall render a responsive gallery with full-screen viewing.  | US-017   | Media appears in reverse chronological grid; selecting item opens full-screen viewer with next/previous navigation.  |
| FR-019 | The system shall provide a recent activity feed across expenses, events, and media.  | US-018   | Feed entries include actor, action type, target item, and relative timestamp; selecting an entry opens the related tab item.  |
| FR-020 | The system shall allow contextual comments on events and photos with moderation controls.  | US-019  | Comment max length is 300 characters; comments show author and timestamp; author can delete own comment; organizer can delete any comment.  |

---

**Feature Area 5:  Mobile-First and Responsive Web Interface**  
This feature area ensures that users can access and operate the trip-planning application comfortably on smartphones, tablets, and desktop browsers. The interface will be designed for small screens first and progressively enhanced for larger screens. 

| ID | Requirement | Related User Stories | Acceptance Conditions |
| ----- | ----- | ----- | ----- |
| FR-021 | The system shall provide a mobile-first responsive interface for all core application features.    | US-006, US-015, US-017   | Budget, Calendar, Gallery, login, registration, and trip-invitation screens must display correctly on mobile, tablet, and desktop screen sizes.   |
| FR-022 | The system shall allow users to complete core actions using touch-friendly controls.  | US-008, US-013, US-016  | Users can add expenses, view balances, add calendar events, upload media, and browse photos using buttons and controls suitable for touch interaction.   |
| FR-023 | The system shall adapt layouts and navigation according to the user’s screen size.  | US-005, US-006, US-015, US-017  | Content must reflow without horizontal scrolling; navigation, tables, forms, calendars, and galleries must remain usable on screens as small as 360 pixels wide.  |
| FR-024 | The system shall maintain readable content and accessible interaction areas on mobile devices.  | US-006, US-011, US-015, US-017  | Text must remain readable, important controls must not overlap, and interactive controls must have sufficiently large touch targets.  |
| FR-25 | The system shall support mobile media upload and viewing.  | US-016, US-017  | Users can select photos or videos from a mobile device, view upload progress, and open uploaded media in the responsive gallery.  |

---

## **Non-Functional Requirements**

Non-functional requirements describe quality attributes, constraints, and operational characteristics of the system. They specify how well the system must perform, not what it must do. Non-functional requirements cover performance, security, scalability, reliability, usability, maintainability, and compliance.

### **Performance**

Specify how quickly and efficiently the system must operate. Include response times, throughput, latency, and resource utilization targets.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-001 | Core API actions must be responsive for normal group-trip usage.  | US-003, US-008, US-013, US-016  | 95th percentile response time under 800 ms for create/read/update actions with up to 20 members per trip and 5,000 trip records.  |
| NR-002 | Client pages must load quickly on mobile networks.  | US-006, US-015, US-017  | First meaningful paint under 3.0 seconds on 4G for key screens (Join, Budget, Calendar, Gallery) on mid-range mobile devices.  |
| NR-003 | Balance and settlement calculations must complete quickly after data changes.  | US-010, US-012  | Running balance recalculation under 1 second for up to 1,000 expenses in one trip.  |

---

### **Security**

Specify security requirements including authentication, authorization, data protection, encryption, and compliance with security standards.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-004 | User credentials must be stored securely.  | US-001, US-002  | Passwords hashed with bcrypt using cost factor at least 10; plaintext passwords never stored or logged.  |
| NR-005 | All protected trip operations must require authenticated and authorized access.  | US-004, US-005, US-007  | 100% of trip read/write endpoints enforce JWT validation plus membership/role check before data access.  |
| NR-006 | Data in transit and file uploads must be encrypted.  | US-016, US-017  | TLS 1.2 or higher required for all HTTP traffic; media upload endpoints reject non-TLS connections.  |

---

### **Scalability**

Specify how the system must scale to accommodate growth in users, data volume, or transaction volume.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-007 | The system must handle concurrent active trip usage without major degradation.  | US-008, US-013, US-016  | Support at least 300 concurrent active users with API error rate under 1% and p95 latency under 1.2 seconds.  |
| NR-008 | The storage and retrieval model must scale with media and activity growth per trip.  | US-016, US-017, US-018  | Support at least 10,000 media items per trip while keeping gallery listing responses under 2 seconds (paginated).  |
| NR-009 | The backend must support peak burst traffic during high trip activity windows.  | US-018, US-019  | Sustain at least 100 requests per second for 5-minute bursts with no data loss and error rate under 1%.  |

---

### **Reliability and Availability**

Specify uptime, fault tolerance, data integrity, and recovery requirements. Define acceptable downtime and recovery time objectives.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-010 | The application must remain available for regular user access.  | All  | Monthly uptime at least 99.5% (excluding planned maintenance announced in advance).  |
| NR-011 | Critical multi-entity actions must preserve data integrity.  | US-014, US-012  | Event+cost combined action is atomic; partial writes are zero in production logs for completed requests.  |
| NR-012 | Backup and recovery must protect trip data continuity.  | US-003 to US-019  | Automated backups at least every 24 hours; recovery point objective at most 24 hours; recovery time objective at most 4 hours.  |

---

### **Usability**

Specify user experience requirements including interface standards, accessibility, internationalization, and user satisfaction metrics.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-013 | The interface must be accessible for mixed-literacy users.  | US-006, US-011, US-015, US-017  | Key flows meet WCAG 2.1 Level AA contrast, keyboard focus, and readable label requirements.  |
| NR-014 | First-time join and orientation must be easy for low-tech users.  | US-005, US-006  | In usability testing, at least 90% of first-time participants complete join flow unaided in 2 minutes or less.  |
| NR-015 | The web app must run consistently on modern desktop and mobile browsers.  | US-001 to US-019  | Full support on the latest two versions of Chrome, Edge, Firefox, Safari, plus responsive layout from 360 px width and above.  |
| NR-016 | The application shall provide a consistent responsive experience across supported mobile, tablet, and desktop devices.  | US-005, US-006, US-015, US-017  | All core screens shall support viewport widths from 360 pixels to desktop widths without horizontal scrolling, overlapping content, or loss of functionality.  |

---

### **Maintainability and Supportability**

Specify code quality, documentation, logging, monitoring, and support requirements to ensure the system can be maintained and operated over time.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-017 | Code quality and tests must support maintainable iteration.  | All | At least 70% automated test coverage on service/business logic modules; lint checks pass in CI.  |
| NR-018 | Operational logging must support troubleshooting and auditability.  | All | Structured logs include request ID, actor ID, action type, and error context for all write operations; logs retained at least 30 days.  |
| NR-019 | The platform must expose health and diagnostics for deployment support.  | All | Health endpoint returns dependency status; startup/readiness checks fail fast when database or storage dependencies are unavailable.  |

---

### **Compliance and Legal**

Specify regulatory and legal requirements your system must comply with, such as data protection laws, industry standards, or contractual obligations.

| ID | Requirement | Related User Stories | Measurable Criteria |
| ----- | ----- | ----- | ----- |
| NR-020 | Personal data handling must follow privacy-by-design principles for educational deployment.  | US-001, US-007, US-016  | Users can request account/trip data deletion; deletion request fulfilled within 30 days; only minimum required personal data is collected.  |
| NR-021 | Financial scope must remain informational and non-payment-processing in v1.  | US-012  | The system does not store payment card data and does not execute bank/payment transfers; settle-up output is advisory only.  |