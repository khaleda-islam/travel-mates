# Travel Mates

**A private, mobile-first workspace where a group plans a trip together: split costs, share a calendar, and keep every photo in one place.**

Travel Mates brings together a Next.js web interface, a Spring Boot REST API secured with JWT, and a MySQL database. Photos and videos upload directly to S3-compatible cloud storage through short-lived pre-signed links.

| Live demo | Source code | Deployment guide |
|---|---|---|
| [Open the app](https://frontend-production-e0cb3c87.up.railway.app/) | [github.com/khaleda-islam/travel-mates](https://github.com/khaleda-islam/travel-mates) | [Railway deployment guide](https://github.com/khaleda-islam/travel-mates/blob/main/DOCS/06_project_setup_guide/railway-deployment.md) |

### Try the demo

Sign in to the live demo with this shared test account:

| Email | Password |
|---|---|
| `mhasan@gmail.com` | `12345678` |

> **Demo notice:**
> - Please use the test account above. New sign-ups need email verification, and the demo's verification emails go to a private test inbox (Mailpit) instead of real email addresses, so a new account cannot be verified.
> - The test account is shared, so other visitors can see and change its trips. Do not enter personal or sensitive information.
> - The app runs on Railway's trial plan and may be offline when the trial credit runs out.

---

## Application Screenshots

### Landing page

![Travel Mates landing page](Design/mockups/actual-screenshot/Landing-page.png)

### My trips

![List of the signed-in user's trips](Design/mockups/actual-screenshot/trips-page.png)

### Budget: balances, ledger and suggested settlements

![Budget page with trip spend, balances, ledger and suggested settlement](Design/mockups/actual-screenshot/budget-page.png)

### Calendar and photos

<p align="center">
  <img src="Design/mockups/actual-screenshot/calender-page.png" alt="Day-by-day trip calendar with search and day filters" width="48%">
  <img src="Design/mockups/actual-screenshot/phptos-page.png" alt="Photo and video upload with the shared trip gallery" width="48%">
</p>

---

## Architecture

The Next.js frontend talks to a stateless Spring Boot API over HTTPS. The API authorizes every trip-scoped request on the server, stores data in MySQL, sends verification emails over SMTP (Mailpit in development), and issues pre-signed URLs so the browser uploads media straight to object storage.

![Travel Mates system architecture](Diagrams/architectural-diagram.png)

### Main components

| Component | Technology | Responsibility |
|---|---|---|
| Web interface | Next.js 16, React 19, TypeScript, Tailwind CSS 4 | Mobile-first screens for trips, budget, calendar and photos |
| API client | Axios, TanStack Query | Shared client that attaches the JWT, plus cached server state |
| REST API | Spring Boot 3.3, Java 21, Spring Security | Authenticate users, enforce trip membership, apply business rules |
| Persistence | Spring Data JPA, MySQL 8.4 | Store users, trips, memberships, expenses, events and media |
| Media storage | S3-compatible storage (AWS SDK) | Hold photos and videos uploaded directly from the browser |
| Email | Spring Mail, Mailpit (development) | Send account verification emails |

### Data model

![Entity relationship diagram](Diagrams/06_erd.png)

### Creating an expense

Every expense request is checked against the trip membership, guarded against duplicates, and split into integer-cent shares across the active members.

![Sequence diagram for creating an expense](Diagrams/04_sequence_create_expense.png)

---

## Features

- **Accounts and sessions:** registration with email verification, and login with a 24-hour JWT session.
- **Trip workspaces:** create a trip with a destination chosen from standard country and city lists, then edit its details.
- **Invite links:** reusable organizer links let friends join without manual setup, and the invite survives a login or sign-up redirect.
- **Private by default:** every trip-scoped endpoint is authorized on the server, so non-members get no access.
- **Shared budget:** log equal-split expenses, see running net balances per member, and get the fewest transfers needed to settle up. Money is stored as integer cents, never floating point, and balances always sum to exactly zero.
- **Shared calendar:** add activities, search by title or place, and filter by day. An event can optionally record its cost as an expense.
- **Photos and videos:** drag-and-drop upload of JPEG, PNG, WebP or MP4 files (up to 25 MB each) straight to cloud storage, with a shared trip gallery.
- **Responsive UI:** designed for phones first, with a sidebar layout on wider screens.

## Technology Stack

| Area | Technologies |
|---|---|
| Frontend | Next.js 16 (App Router), React 19, TypeScript, Tailwind CSS 4, TanStack Query, Axios |
| Backend and API | Java 21, Spring Boot 3.3, Spring Web, Spring Security, Bean Validation |
| Data | MySQL 8.4, Spring Data JPA, Hibernate |
| Media and email | AWS SDK for S3 (pre-signed uploads), Spring Mail, Mailpit |
| Testing | JUnit 5, Spring Boot Test and MockMvc, H2 (backend); Jest, React Testing Library (frontend) |
| Packaging and deployment | Docker, Docker Compose, Railway, Maven wrapper, npm |

---

## Engineering Approach

Travel Mates was built with **spec-driven development**: requirements, contracts and acceptance criteria were written before the code, and work proceeded one user story at a time.

- **Specifications** in [`specs/`](specs/) define the MVP scope, domain model, interface contracts, engineering guardrails and the implementation plan.
- **AI-assisted workflow:** project-wide guidance in [Copilot instructions](.github/copilot-instructions.md), and reusable skills for [backend](.github/skills/onetrip-backend-spring/SKILL.md), [frontend](.github/skills/onetrip-frontend-nextjs/SKILL.md), [local environment](.github/skills/onetrip-local-environment/SKILL.md) and [story implementation](.github/skills/onetrip-story-implementation/SKILL.md).
- **Verification** through backend unit, integration and MockMvc tests, plus frontend component tests.

---

## Run Locally

### Prerequisites

- JDK 21
- Node.js 20 or newer, and npm
- Docker Desktop

### 1. Start MySQL

```powershell
cd Backend
docker compose up -d
```

This creates MySQL 8.4 with database and user `onetrip` on port 3306. The credentials are in [`Backend/docker-compose.yml`](Backend/docker-compose.yml).

### 2. Start Mailpit (catches verification emails)

```powershell
docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit
```

The inbox is at `http://localhost:8025`.

### 3. Start the backend

`JWT_SECRET` has no default and must be set in the same terminal:

```powershell
cd Backend
$env:JWT_SECRET = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
.\mvnw.cmd spring-boot:run
```

The API is served at `http://localhost:8080/api/v1`. Check it at `http://localhost:8080/api/v1/health`.

### 4. Start the frontend

```powershell
cd Frontend
npm install
npm run dev
```

Open `http://localhost:3000`. Optionally copy `Frontend/.env.example` to `.env.local` to change `NEXT_PUBLIC_API_URL` (default `http://localhost:8080`).

### Configuration

| Variable | Default (local) | Purpose |
|---|---|---|
| `JWT_SECRET` | none, required | Base64 signing key of at least 32 bytes |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local MySQL on `3306` | Database connection |
| `FRONTEND_URL` | `http://localhost:3000` | Allowed CORS origin and link target in emails |
| `SMTP_HOST`, `SMTP_PORT` | `localhost`, `1025` | Mail server (Mailpit locally) |
| `MEDIA_BUCKET`, `MEDIA_REGION`, `MEDIA_ENDPOINT` | see `application.properties` | S3-compatible media storage |

The full Windows walkthrough is in the [Project Setup Guide](DOCS/06_project_setup_guide/06_project_setup_guide.md).

---

## API

All endpoints are under `/api/v1`. Only health, register, login, email verification and the invite preview are public; everything else requires a `Bearer` token and trip membership.

| Resource | Base path |
|---|---|
| Authentication | `/auth` (`register`, `login`, `verify`) |
| Locations | `/locations/countries`, `/locations/countries/{countryId}/cities` |
| Trips | `/trips`, `/trips/{tripId}` |
| Invites | `/trips/{tripId}/invites`, `/invites/{inviteToken}` (preview and `join`) |
| Expenses | `/trips/{tripId}/expenses` |
| Balances | `/trips/{tripId}/balances` |
| Settlements | `/trips/{tripId}/settlements` |
| Calendar | `/trips/{tripId}/events`, `/trips/{tripId}/events-with-expense` |
| Media | `/trips/{tripId}/media` (`sign` issues a pre-signed upload link) |

---

## Tests and Build

Backend tests use an in-memory H2 database, so MySQL does not need to be running:

```powershell
cd Backend
.\mvnw.cmd test
```

Frontend tests, lint and production build:

```powershell
cd Frontend
npm test
npm run lint
npm run build
```

---

## Project Structure

```text
travel-mates/
├── Backend/                  # Spring Boot API
│   ├── src/main/java/com/onetrip/
│   │   ├── controller/       # REST endpoints
│   │   ├── service/          # Business rules
│   │   ├── repository/       # Spring Data JPA repositories
│   │   ├── model/            # JPA entities
│   │   ├── dto/              # Request and response contracts
│   │   ├── security/         # Membership authorization
│   │   └── config/           # Security, JWT and media configuration
│   ├── src/test/             # Unit, integration and MockMvc tests
│   └── docker-compose.yml    # Local MySQL
├── Frontend/                 # Next.js application
│   └── src/
│       ├── app/              # App Router pages
│       ├── components/       # Shared UI and trip components
│       ├── features/         # auth, trips, expenses, calendar, media
│       └── lib/              # API client and helpers
├── specs/                    # Specifications, contracts and implementation plan
├── DOCS/                     # Planning, setup and deployment documents
├── Design/                   # Style guide, prototypes and screenshots
└── Diagrams/                 # UML, ERD and architecture diagrams
```

## Further Documentation

- [Project Setup Guide](DOCS/06_project_setup_guide/06_project_setup_guide.md)
- [Railway Deployment Guide](https://github.com/khaleda-islam/travel-mates/blob/main/DOCS/06_project_setup_guide/railway-deployment.md)
- [Final Technical Report](DOCS/OneTrip%20-%20Final%20Technical%20Report.md)
- [MVP Specification](specs/specs.md)
- [Design Notes](Design/README.md)

## License

Released under the [MIT License](LICENSE).
