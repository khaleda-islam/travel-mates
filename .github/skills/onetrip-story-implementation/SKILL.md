---
name: onetrip-story-implementation
description: "Use when implementing, reviewing or planning any Travel Mates Iteration 1 user story (US-001 to US-017 in scope list) or implementation-plan task (T-xxx). Enforces the one-story-at-a-time SDD workflow: identify US/FR/AC/T, read specs, touch only authorized files, stop on ambiguity, test, hand off to the human for git. Trigger on 'implement US-', 'start task T-', 'next story', 'invite', 'join', 'expense', 'calendar', 'media' work."
---

# Travel Mates: implement one story (SDD workflow)

Canonical rules: `.github/copilot-instructions.md`. This skill is the step-by-step procedure.

## Iteration 1 scope (only these)
US-001 register/verify, US-002 login/JWT, US-003 create trip, US-004 invite links, US-005 join by link, US-007 membership isolation, US-008 equal-split expense, US-010 balances, US-013 calendar event, US-016 direct media upload, US-017 gallery.
Out of scope: custom splits (US-009), settlement, payments, activity feed, comments, offline, public trips, account deletion.

## Procedure
1. **Identify** the single `US-xxx`, its `FR-xxx`, `AC-xxx`, `SC-xxx` (traceability table at the end of `specs/specs.md`) and the `T-xxx` task in `specs/implementation-plan.md`.
2. **Read** the matching section of `specs/specs.md`, `specs/contracts/interfaces.md` (endpoints/status codes), `specs/contracts/domain.md` (entities/invariants) and `specs/engineering-guardrails.md`.
3. **Check the gate**: the human pre-coding gate (`specs/specs.md` section 14) must be accepted. If the spec is still Draft, ask before coding.
4. **Scope files**: edit only the "Authorized files" of the active task. If a file outside the list is needed, or the repo differs from the plan (for example plan says `MembershipPolicy`, repo has `WorkspaceSecurityService`), stop and ask.
5. **Stop and ask** (use the ask tool) when a status code, permission, threshold, retry rule, field or edge case is unspecified. Never apply a "reasonable default".
6. **Implement** following the `onetrip-backend-spring` and/or `onetrip-frontend-nextjs` skills.
7. **Test** each Given/When/Then criterion; include tenant-isolation and (for money) zero-sum regression tests.
8. **Verify** with the smallest relevant commands: `cd Backend; .\mvnw.cmd test` and `cd Frontend; npm test; npm run lint; npm run build`. Never claim success for a command not run.
9. **Handoff**: summarize changes, mapped US/FR/AC/T, and suggest a branch name `feature/US-xxx-<slug>`.

## Hard rules
- Never run git commands (no stage/commit/push/branch/merge/stash). Source control belongs to the human.
- One story at a time; no mixing refactors, dependency upgrades or formatting-only edits.
- Do not change Spring Boot/Next.js/Java/MySQL versions without a human decision (`Backend/pom.xml` declares Spring Boot 4.1.1 while specs target 3.x: ask).
- Never log or return passwords, JWTs, invite/verification/upload tokens, signed URLs or secrets.
- Known plan-vs-spec differences: `DOCS/05_iteration1/iteration1_plan.md` task IDs (T-007, T-008) differ from `specs/implementation-plan.md`, and its invite/join endpoints differ from `specs/contracts/interfaces.md`. The specs win; confirm with the human.
