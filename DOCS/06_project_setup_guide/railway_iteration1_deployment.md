# Travel Mates iteration-one deployment: Railway only

This guide deploys the `iteration1deployment` branch of `khaleda-islam/travel-mates`.
All four services run in **one Railway project and environment**. The assessor
opens the frontend HTTPS URL; nothing runs on your laptop after deployment.

## 1. What is being deployed

| Service name (use exactly) | Source | Public access | Persistent storage |
| --- | --- | --- | --- |
| `MySQL` | Railway MySQL template | None | Template volume at `/var/lib/mysql` |
| `mailpit` | Docker image `axllent/mailpit:latest` | Password-protected inbox, port 8025 | Volume at `/data` |
| `backend` | Repository, root `/Backend` | HTTPS API, port 8080 | MySQL |
| `frontend` | Repository, root `/Frontend` | HTTPS app, port 3000 | MySQL through API |

Use one replica of each service. Keep them in the same region where possible.
MySQL and SMTP communicate over Railway's encrypted private network.

**Demo email behavior:** Mailpit captures emails. It does not deliver messages to
Gmail/Outlook. Give the assessor the protected inbox URL and credentials privately.
Anyone with those inbox credentials can see all demo verification messages. Use
demo accounts only. If the rubric requires individual real inbox delivery, this
architecture needs an external HTTPS email provider instead.

Working features: registration, verification, login/logout, trip creation and
listing/detail, organizer invites/revocation, joining, calendar creation/listing,
and balance calculation. Expense create/list endpoints are missing; the Budget
form cannot submit successfully. Photos is a placeholder. Hosting does not add
these features. Do not list them as completed in the submission.

## 2. Publish the deployment branch

The deployment changes must be committed and present on GitHub before Railway
can build them. From the repository root, check:

```bash
git branch --show-current
git log -1 --oneline
git status --short
```

The branch must be `iteration1deployment`. If the branch has not already been
pushed, run:

```bash
git push -u origin iteration1deployment
```

If authentication fails, authenticate through your Git credential manager or
`gh auth login --hostname github.com`, then retry. Organization permissions may
require a repository administrator. Do not paste tokens into source files.

## 3. Create the Railway project

1. Sign in at <https://railway.com> using GitHub.
2. Check the account's trial status/credit and any verification requirements.
3. Create an **Empty Project**, named `Travel Mates Iteration 1`.
4. Use its `production` environment for all four services below.
5. Under project/workspace usage, enable available usage alerts or spending limits.
6. Authorize Railway's GitHub app for `khaleda-islam/travel-mates`. If the repository is
   missing, ask the organization owner to approve access to that repository.

Trial credit is shared by all services, not granted separately per service.
Current advertised trial: $5 credit, up to 30 days; it may run out earlier.
Check the live plan page before grading. Never assume the app remains online
after credit expires. Do not upgrade to a paid plan without deciding your budget.

## 4. Add MySQL

1. On the project canvas select **New / Add Service → Database → MySQL**.
2. Keep or rename the service to exactly `MySQL` (case matters in references).
3. Wait until it is running; check deployment logs for readiness.
4. Confirm it has a volume mounted at `/var/lib/mysql`.
5. In **Variables**, confirm `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`,
   `MYSQLPASSWORD`, and `MYSQLDATABASE` are populated.
6. Keep generated credentials and the database name. The application does not
   require the database to be named `onetrip`.
7. Keep public networking/TCP proxy disabled; backend access is private.

Do not paste `MYSQL_URL` into `DB_URL`: Spring needs a `jdbc:mysql://...` URL.
The database starts empty. Local accounts and trips are not automatically copied.
Hibernate creates/updates the application tables when the backend starts.

## 5. Add Mailpit and protect the inbox

1. Select **New / Add Service → Docker Image** (or deploy an image).
2. Enter `axllent/mailpit:latest` and name the service exactly `mailpit`.
3. Before making it public, add these under **Variables** using the raw editor:

```dotenv
MP_UI_BIND_ADDR=[::]:8025
MP_SMTP_BIND_ADDR=[::]:1025
MP_DATABASE=/data/mailpit.db
MP_MAX_MESSAGES=100
MP_UI_AUTH=assessor:REPLACE_WITH_A_LONG_RANDOM_PASSWORD
```

Replace the password; choose one without spaces or colons. Do not include shell
quotes around values in Railway's raw variable editor. Generate a password with
`openssl rand -hex 24` if desired, and store it in a password manager.

4. Add a volume mounted at `/data` so captured messages survive redeploys.
5. Leave SMTP authentication unset. No SMTP forwarding/relay is configured.
   Private-only SMTP is sufficient for this demo.
6. Deploy/apply the staged changes. In **Settings → Networking → Public
   Networking**, generate an HTTPS domain targeting **8025**.
7. Open that URL. It must ask for username `assessor` and your chosen password.
   Confirm private browsing without credentials cannot see the inbox.
8. Do not add a public TCP proxy for port 1025. Do not configure an HTTP health
   check at `/`: the inbox correctly returns 401 without authentication.

Do not use an unsecured Mailpit template without checking its authentication
variables. This guide creates the image service directly to keep the settings
explicit. Once deployed, record its image version/digest if you need to reproduce
the identical image later; `latest` can change on a future pull.

## 6. Deploy the backend

1. Add a service from **GitHub Repo → khaleda-islam/travel-mates**. Name it `backend`.
2. Set the source branch to **iteration1deployment**.
3. Set **Root Directory** to `/Backend`. If an initial automatic build fails
   before this is set, correct the setting and deploy again.
4. Railway should detect `Backend/Dockerfile` and use the Dockerfile builder.
   If selecting the builder manually, choose Dockerfile, with `Dockerfile`
   relative to the service root. Leave custom build/start command overrides empty.
5. Add these variables in the raw editor:

```dotenv
PORT=8080
DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}
DB_USERNAME=${{MySQL.MYSQLUSER}}
DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
JWT_SECRET=REPLACE_WITH_BASE64_SECRET
JWT_TTL_SECONDS=86400
FRONTEND_URL=https://example.invalid
SMTP_HOST=${{mailpit.RAILWAY_PRIVATE_DOMAIN}}
SMTP_PORT=1025
SMTP_AUTH=false
SMTP_STARTTLS=false
MAIL_FROM=noreply@onetrip.example
```

Railway resolves the `${{...}}` references. These are dashboard values, not shell
commands. Do not substitute public database addresses. If service names differ,
update the reference names or use Railway's variable-reference picker.

Generate `JWT_SECRET` locally:

```bash
openssl rand -base64 32
```

Paste the output only into Railway's `JWT_SECRET` value. Keep it stable across
deployments. It must decode to at least 32 bytes. Do not commit the value.

`https://example.invalid` is a temporary frontend placeholder to break the
initial URL-creation dependency. Registration and browser API access are not ready
until step 8 replaces it. Do not share the app yet.

6. In **Settings → Deploy**, set **Healthcheck Path** to `/api/v1/health` and
   timeout to **300 seconds**. Choose restart on failure, with a finite retry
   limit if the plan offers it.
7. Deploy/apply all pending changes. Wait for the build and deployment to succeed.
8. Generate the backend HTTPS domain targeting **8080**. Record the full URL.
9. Open `https://YOUR_BACKEND_DOMAIN/api/v1/health`. Expect:

```json
{"status":"UP"}
```

The endpoint checks database connectivity and reveals no component details.
SMTP is deliberately excluded from readiness; registration verifies email delivery.
Unauthenticated `GET /api/v1/trips` must still return 401.

## 7. Deploy the frontend

1. Add another GitHub service from the same repository. Name it `frontend`.
2. Select branch **iteration1deployment** and root directory `/Frontend`.
3. Confirm it uses `Frontend/Dockerfile`. Leave build/start overrides empty.
   The Docker image runs the standalone production server, not `next dev`.
4. Set variables, replacing the URL with the backend domain from step 6:

```dotenv
PORT=3000
HOSTNAME=::
NEXT_PUBLIC_API_URL=https://YOUR_BACKEND_DOMAIN
```

No `/api/v1` suffix and no trailing slash. This URL must be public HTTPS:
the user's browser cannot resolve `backend.railway.internal`. Railway passes this
variable to the Docker build through its declared build argument. The build fails
if it is empty instead of silently embedding localhost.

5. Set health-check path to `/` with a 300-second timeout. Deploy the service.
   The build installs locked dependencies, downloads the Google Fonts used by
   the app, and creates a minimal standalone server with static assets.
6. Generate its public HTTPS domain targeting **3000**. Record the full URL.
7. Open it and confirm the landing page loads with its normal styling.

`NEXT_PUBLIC_API_URL` is compiled into browser JavaScript. If the API URL changes,
perform a new frontend build/deployment; merely restarting the old image is not
enough. Never put DB passwords or JWT secrets in this service or any `NEXT_PUBLIC_`
variable.

## 8. Set the final frontend address in the backend

1. Open `backend → Variables`.
2. Replace `FRONTEND_URL` with the exact frontend origin, such as
   `https://frontend-production-xxxx.up.railway.app`.
3. Include `https://`, without a trailing slash or a page path. Use just this one
   origin: the same setting is also used to construct email and invite links.
4. Apply changes and redeploy the backend. Keep its other values unchanged.
5. Confirm backend health is UP again.
6. Discard any verification messages generated with the temporary URL; register
   fresh demo accounts now. There is currently no verification-resend endpoint.

## 9. Acceptance test before submitting

Run these only after all services are active. Replace domains with your URLs:

```bash
curl -fsS https://YOUR_BACKEND_DOMAIN/api/v1/health
curl -i https://YOUR_BACKEND_DOMAIN/api/v1/trips
curl -I https://YOUR_FRONTEND_DOMAIN
curl -I https://YOUR_MAILPIT_DOMAIN
```

Expect backend health 200 with UP, trips 401, frontend 200, and Mailpit 401 when
no inbox credentials are supplied. If HEAD is not supported, use `curl -i`.

Then complete the browser flow:

1. Use a fresh browser/private window. Register `organizer-demo@example.com`.
2. Open the protected Mailpit URL in another tab and authenticate.
3. Open the message for that exact recipient; follow its verification link.
   It must point at the deployed frontend, never localhost or example.invalid.
4. Select **Verify my email** and log in on the deployed frontend.
5. Create a dated trip. Refresh and confirm it persists.
6. Generate an invite. Copy it into a different browser profile/private session.
7. Register `member-demo@example.com`, retrieve its separate message, verify,
   log in, and explicitly join. Confirm the trip becomes visible.
8. Add a calendar event within the trip dates. Refresh the other account's
   Calendar page and confirm it appears. Times use America/Toronto.
9. Confirm Budget displays member balances. Do not submit an expense: that API
   is not implemented. Photos is a placeholder.
10. Confirm a logged-in third account without membership cannot open the trip.
11. Redeploy the backend; confirm accounts/trip/events still exist in MySQL.
12. Stop local frontend/backend terminals, then repeat login from a phone on
    mobile data. This proves the app is independent of the laptop.

Record the test date, URLs, deployment commit, and screenshots for the assignment.

## 10. Submit and keep it available for grading

Supply the frontend URL as the main deployed application link. Include:

```text
Travel Mates iteration 1
Application: https://YOUR_FRONTEND_DOMAIN
Demo inbox: https://YOUR_MAILPIT_DOMAIN
Email verification: messages are captured in the demo inbox, not sent to Gmail.
Inbox credentials and optional demo-account credentials: supplied privately.
Source branch: iteration1deployment
Available through: <your grading date>
Known incomplete features: expense entry/ledger API, photo sharing.
```

Do not put credentials in a public README, issue, or screenshot. Keep the project
and its volumes until grading finishes, and check remaining credit before the demo.
If credits cannot cover the grading window, choose a budgeted paid plan or arrange
the demonstration window with the instructor. Do not delete MySQL or its volume
to save money while grading is pending.

## 11. Troubleshooting

| Symptom | Check and fix |
| --- | --- |
| Railway cannot find the repo/branch | Push this branch; approve the Railway GitHub app for the organization repo. |
| Build reports no app/Dockerfile | Check case-sensitive root `/Backend` or `/Frontend`; remove unrelated start/build overrides. |
| Frontend build fails at `test -n` | Set `NEXT_PUBLIC_API_URL` before building. |
| Google Fonts download fails | Retry build and check Railway trial outbound-network restrictions. This build needs Google Fonts access. |
| Backend JWT startup error | Set a valid Base64 `JWT_SECRET` decoding to at least 32 bytes. |
| MySQL connection refused/access denied | MySQL must be running in the same environment. Recheck all five template variables and the JDBC prefix. |
| Database health is DOWN/503 | Inspect backend and MySQL logs; confirm the volume/database is ready and references resolve. |
| API/domain returns 502 | Check process logs and domain target port: frontend 3000, backend 8080, Mailpit 8025. |
| Frontend requests localhost | Rebuild frontend with its public backend URL; inspect browser Network requests. |
| Browser reports CORS failure | Backend `FRONTEND_URL` must match the frontend origin exactly; redeploy backend. |
| Registration cannot send email | Check Mailpit is active, SMTP host is its private domain, port is 1025, and auth/TLS are off as configured. |
| Email points at localhost/example.invalid | Update backend `FRONTEND_URL`, redeploy, and register a new address. |
| Duplicate email after SMTP failure | Account may already be committed. There is no resend endpoint; fix SMTP and use a new demo address. |
| Verification fails | Use the newest correct message; tokens expire in 24 hours and can be used once. |
| Everyone is logged out after deploy | Check the JWT signing secret did not change. |
| Invite generation forbidden | Only the trip organizer can generate/revoke links. |
| Lost messages after Mailpit redeploy | Check `/data` volume and `MP_DATABASE=/data/mailpit.db`. |
| Services stop unexpectedly | Check trial expiry/credit, service logs, and resource metrics for memory limits. |

## 12. Local verification and optional container checks

With JDK 21 selected, run in `Backend/`:

```bash
./mvnw verify
```

Run in `Frontend/`:

```bash
npm ci
npm test -- --runInBand
npx tsc --noEmit
npm run lint
npm run build
```

Docker is not required on your laptop to deploy through Railway's GitHub builds.
If Docker Desktop is available, validate the images from the repository root:

```bash
docker build -t onetrip-backend:iteration1 ./Backend
docker build --build-arg NEXT_PUBLIC_API_URL=https://YOUR_BACKEND_DOMAIN -t onetrip-frontend:iteration1 ./Frontend
```

The backend image packages without running tests, so run `./mvnw verify` before
publishing changes. This keeps credentials and external services out of image builds.

Validation results from preparing this branch are recorded in
`railway_iteration1_validation.md`. Dashboard deployment and browser acceptance
remain necessary even if local tests pass.

## References

- [Railway Dockerfiles and build arguments](https://docs.railway.com/builds/dockerfiles)
- [Railway monorepos](https://docs.railway.com/deployments/monorepo)
- [Railway MySQL variables](https://docs.railway.com/databases/mysql)
- [Railway private networking](https://docs.railway.com/networking/private-networking)
- [Railway health checks](https://docs.railway.com/deployments/healthchecks)
- [Railway free trial and limits](https://docs.railway.com/pricing/free-trial)
- [Mailpit web authentication](https://mailpit.axllent.org/docs/configuration/http/)
- [Mailpit persistent storage](https://mailpit.axllent.org/docs/configuration/email-storage/)

No legacy `railway.json` is required: configure the service roots, ports, and
health checks in the dashboard. Railway's current documentation deprecates that
legacy configuration format for new services.
