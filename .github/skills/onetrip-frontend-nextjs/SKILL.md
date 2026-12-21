---
name: onetrip-frontend-nextjs
description: "Use when writing or reviewing Travel Mates frontend code under Frontend/: Next.js 16 App Router pages, React 19 components, TanStack Query hooks, the shared Axios client, auth/session handling, invite-context preservation, mobile-first Tailwind UI, accessibility and Jest/React Testing Library tests."
---

# Travel Mates frontend conventions (Next.js 16, React 19, TypeScript, Tailwind 4)

**Before any frontend change** read `Frontend/AGENTS.md` and the relevant guide in `Frontend/node_modules/next/dist/docs/` (Next.js 16 differs from older versions). Run `npm install` first if `node_modules` is missing.

## Structure
- Thin route files in `src/app/` (existing: `login`, `register`, `verify-email`, `trips`, `trips/[tripId]/{budget,calendar,photos}`).
- Feature code in `src/features/{auth,trips,expenses,calendar,media}/`; existing trip components in `src/components/trips/`; shared UI in `src/components/ui/` (`Button`, `Modal`, `TextField`).
- Tests next to the file: `*.test.tsx`.

## Rules
- All backend calls through the shared Axios client `src/lib/api.ts` (base URL `NEXT_PUBLIC_API_URL`, default `http://localhost:8080`, plus `/api/v1`). No feature-local clients; never call MySQL or cloud providers directly except the pre-signed upload URL.
- Token handling only via `src/lib/auth-token.ts`. On 401 clear token and go to login; 403 show a plain-language access message; 404 a safe not-found message.
- TanStack Query hooks live in the feature module and define loading, error, retry and invalidation.
- Preserve the invite token through registration/login and return the user to the join confirmation / intended trip. Preserve form state on retryable network errors.
- **UX:** mobile first from 360 px, no horizontal scroll, controls >= 44 px, visible focus, labelled inputs, WCAG 2.1 AA. Light theme only. Use theme tokens from `globals.css` (no raw Tailwind palette colors); `font-display` headings, `font-sans` body, `font-mono` small uppercase labels; text stays `text-foreground`.
- Plain-language errors and empty states; never show raw error codes.
- Route guards are UX only; the backend enforces authorization.

## Verify
`cd Frontend; npm test; npm run lint; npm run build`.
