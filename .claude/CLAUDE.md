# Travel Mates Claude Project Instructions

Use `.github/copilot-instructions.md` as the canonical project guidance for Claude, Copilot, and other AI agents working in this repository.

The mandatory rules are:

- Work one user story at a time and reference the corresponding `US-xxx`, `FR-xxx`, `AC-xxx`, and `T-xxx` before changing code.
- Read `specs/specs.md`, the relevant contract files, `specs/implementation-plan.md`, and `specs/engineering-guardrails.md` before implementation.
- Never run git commands; source control belongs to the human.
- Modify only files authorized by the active implementation-plan task.
- Stop and ask when requirements, contracts, permissions, thresholds, provider behavior, or file scope are ambiguous.
- Preserve server-side tenant isolation on every trip-scoped endpoint.
- Preserve the integer-cents `BIGINT`/`long` ledger and exact zero-sum balance invariant.
- Keep Iteration 1 limited to the 11 Must-Have stories; custom splits, settlement, payments, comments, activity feeds, and other non-goals are deferred.
- Follow Spring Boot/Java 21 backend, Next.js 16/React 19 frontend, MySQL 8, Gitflow, direct cloud media upload, and the repository’s testing conventions.

Before frontend changes, also read and obey `Frontend/AGENTS.md`, including its requirement to consult the installed Next.js 16 guides under `node_modules/next/dist/docs/`.

The full instructions, endpoint contracts, media limits, retry policies, testing commands, stop conditions, and scaffold-divergence warnings are in `.github/copilot-instructions.md`.

