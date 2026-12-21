# Travel Mates Frontend

Next.js 16 (App Router, React 19) · TypeScript · Tailwind CSS 4 · TanStack Query + Axios · Jest · hosted on Vercel

## Run locally

```bash
cp .env.example .env.local   # points the app at the local backend
npm install
npm run dev
```
Open http://localhost:3000. Start the backend first (see `../Backend/README.md`).

**WebStorm / IntelliJ:** open the `Frontend/` folder, then run the `dev` script from the npm tool window.

## Scripts

| Command | What it does |
|---|---|
| `npm run dev` | Dev server on port 3000 |
| `npm test` | Jest + React Testing Library |
| `npm run lint` | ESLint |
| `npm run build` | Production build (run before opening a PR) |

## Project structure

```
src/
  app/                 Routes (App Router). Keep page files thin.
  components/ui/       Shared building blocks: Button, TextField, Modal. Reuse these.
  features/<feature>/  One folder per feature: trips, auth, expenses, calendar, media
                       (API hooks, types and feature components live together)
  lib/api.ts           Shared Axios client — base URL + JWT Bearer header
  lib/auth-token.ts    Where the JWT is stored
```

## UI conventions

- **Mobile first:** design for ~375px wide, then add `sm:` / `md:` styles.
- **Use the theme tokens** from `globals.css`, never raw Tailwind colors like `bg-blue-500`. Palette and mockups: `../Design/README.md`.
  - Cards ("bubbles"): `bg-sage`, `bg-lake`, `bg-lake-mid` with `rounded-bubble`
  - Buttons: `bg-primary`; supporting text: `text-muted-foreground`; errors: `text-danger`
  - **All text is black** (`text-foreground`), including on buttons and cards
- **Fonts:** `font-display` (Montserrat) for headings, `font-sans` (Inter) for body, `font-mono` (JetBrains Mono) for small uppercase labels.
- **Light theme only** for the MVP — no dark mode.
- **Touch targets at least 44px** (`min-h-11`). The shared Button and TextField already do this.
- **Plain language** for errors and empty states (our Non-Technical Attendee persona): say what to do, never show error codes.
- Fetch data with TanStack Query hooks inside `features/<feature>/`, always via `api` from `lib/api.ts`.
- Put tests next to the file they test: `Thing.test.tsx`.


## T-003: Registration and login

- `/register`: display name, email and password with client validation. The API
  receives `{ displayName, email, password }`. Registration requires at least
  eight password characters and a display name of at most 100 characters.
- `/login`: validates email and required password, then calls `/api/v1/auth/login`.
  Login uses the server's credential rules; it does not impose a new minimum length.
- Duplicate email errors offer a login link; successful registration displays
  verification guidance and does not save a token or grant trip access.
- Successful login stores the JWT in the existing `onetrip_token` localStorage
  entry. Its server-issued `exp` is the expiration source, checked against the
  login response's `expiresAt`. The current backend defaults to 24 hours; the
  frontend never extends that period and has no refresh-token flow.
- `/trips` and its children have a client session guard. Expiration, logout in
  another tab, or a protected HTTP 401 clears access/cached private data and sends
  the visitor to login. These guards are UX only; backend JWT and membership
  checks remain authoritative.
- Login and registration links preserve a safe local `returnTo`, or an optional
  `inviteToken`. Only destination context is retained in sessionStorage to survive
  registration and reloads. Passwords never enter browser storage, URLs, logs, or
  snapshots. API mutations do not retry automatically, and their credential-bearing
  state is reset after completion.

### Integration dependencies

Email delivery links to `/verify-email?token=...`. The page requires an explicit
"Verify my email" action, then calls `GET /api/v1/auth/verify?token=...`.
A valid unused token verifies the account and is consumed atomically. Invalid,
expired, and previously used links receive HTTP 400 with plain-language guidance.
Verification does not issue a JWT: use the login link and enter the account password.
Registration tokens expire after 24 hours. A missing Mailpit link/page should be
resolved by restarting the frontend/backend with this expanded US-001 implementation.
For the temporary H2 setup, restarting the backend deletes accounts/tokens: register
again and use the newest email. SMTP resend and password reset are still separate work.

Pending invites return to `/join?token=...`, as specified in the interface contract.
The invite landing page/join feature must be delivered separately; T-003 preserves
context without accepting membership or claiming that this route already works.
Password reset and verification resend have no endpoints and are not shown as
working controls. The old prototype's 30-day session is superseded by the current
24-hour backend contract.

### Acceptance checks

Run `npm test -- --runInBand`, `npm run lint`, `npx tsc --noEmit`, and
`npm run build` from `Frontend/`. The build downloads the project's Google Fonts
and Turbopack's CSS worker needs local process/port access.

With the backend running and `NEXT_PUBLIC_API_URL` configured, check:

1. At 360px, tablet and desktop widths, keyboard through both forms; verify visible
   focus, associated error text, readable controls and no horizontal scrolling.
2. Register with a new email; confirm the check-email screen and delivery of the
   verification message. Retry an existing email and follow the login link.
3. Log in with a VERIFIED test account; confirm the trips page and a Bearer header
   on its API request. Reload to confirm session restoration.
4. Reject wrong credentials and an UNVERIFIED account without navigation/token
   issuance. Disconnect the backend and verify readable errors and retained input.
5. Expire a test token, or remove it from another tab; confirm protected content
   disappears and login retains the intended local trip destination.
6. Open the Mailpit email link, select "Verify my email", then log in with that
   account and confirm protected trip access. A second use of the link must fail.
7. Preserve `inviteToken` across registration/login; final invite navigation is
   dependency-blocked until the separate invite landing/join features ship.

Implementation verification in the coding environment: Jest, ESLint and TypeScript
checks passed. The standard Turbopack production build is blocked by the environment
denying its CSS worker permission to bind a local port (`Operation not permitted`).
`npm run build -- --webpack` passed route compilation/prerendering, but the current
Tailwind loader is configured only for Turbopack; this diagnostic is not a substitute
for the standard build or a styled browser acceptance check. Run the standard build
and the viewport/API checks above in the normal development environment before merge.
