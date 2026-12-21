# Deployment preparation validation

Date: October 25, 2026 (America/Toronto).
Branch: `iteration1deployment`.

| Check | Result |
| --- | --- |
| Backend `./mvnw verify` using Java 21 | Passed: 128 tests, no failures; executable JAR packaged |
| Frontend Jest after Next.js patch | Passed: 17 suites, 117 tests |
| Frontend `npx tsc --noEmit` | Passed |
| Frontend standard `npm run build` after patch | Passed: Next.js 16.4.3, Turbopack; standalone output generated |
| Dependency installation audit after patch | npm reported zero vulnerabilities |
| Frontend `npm run lint` | Failed on 12 existing errors in `src/app/trips/[tripId]/budget/page.tsx`: explicit `any` types and synchronous state updates inside an effect |
| Packaged backend HTTP smoke test, isolated H2 database | Health endpoint returned `{"status":"UP"}`; unauthenticated trips request returned 401 |
| Standalone production frontend HTTP smoke test | Landing page and generated CSS asset both returned 200 on a separate test port |
| `git diff --check` | Passed before commit |
| Docker image builds | Not run: Docker command unavailable in this environment |
| Railway resources, private MySQL/SMTP, public domains | Not verified: Railway account integration not connected during preparation |
| Public browser registration/email/invite/calendar walkthrough | Pending actual Railway deployment |

Next.js and eslint-config-next were patched from 16.4.0 to 16.4.3 after npm's
production dependency audit reported critical/high advisories and identified
16.4.3 as a fix. The lockfile is committed. The frontend build and tests above
were repeated after the patch. Local Node is 23.3.0 and emitted engine warnings;
the deployment image uses Node 22 instead.

Initial sandboxed builds could not download Google Fonts or open a Turbopack
worker port. The final elevated build with patched Next.js completed successfully.
Backend checks required elevated access to Maven's dependency cache. Test HTTP
checks used alternate ports and did not replace the existing local app servers.
The packaged backend smoke test used an isolated in-memory H2 database, not the
user's local MySQL data. No claim of tested Railway MySQL/SMTP connectivity is made.

Lint failures are outside the deployment configuration changes and were not
suppressed. Expense APIs and Photos remain incomplete. Run the public acceptance
steps in [the deployment guide](railway_iteration1_deployment.md) before submission.
