# Travel Mates: Railway Deployment Guide

How to deploy Travel Mates to [Railway](https://railway.com) from the `main` branch of `khaleda-islam/travel-mates`. Four services run in one Railway project and environment:

| Service name (use exactly) | Source | Public access | Port |
| --- | --- | --- | --- |
| `MySQL` | Railway MySQL database | None (private network only) | 3306 |
| `mailpit` | Docker image `axllent/mailpit:latest` | Password-protected inbox | 8025 (web), 1025 (SMTP, private) |
| `backend` | GitHub repo, root directory `/Backend` | HTTPS API | 8080 |
| `frontend` | GitHub repo, root directory `/Frontend` | HTTPS app | 3000 |

Create them in this order, because each service needs values from the one before it. Service names are case-sensitive: the backend variables refer to `MySQL` and `mailpit` by name.

**Demo email behavior:** Mailpit only captures emails; it does not deliver them to Gmail or Outlook. Every verification email appears in the Mailpit inbox, so use demo accounts and share the inbox credentials only with people who should see them.

## 1. Before you start

- Push the code to GitHub (`main` branch).
- Generate a **JWT secret** (Base64, at least 32 bytes). In PowerShell:

  ```powershell
  [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
  ```

  Store it in a password manager. Paste it only into Railway. Never commit it, and keep it unchanged afterwards: changing it logs everyone out.
- Generate a **Mailpit inbox password** (no spaces or colons):

  ```powershell
  -join ((48..57)+(97..122) | Get-Random -Count 24 | ForEach-Object {[char]$_})
  ```

- Railway's trial gives a small credit shared by all services. Check the plan page and enable a usage alert.

## 2. Create the project

1. Sign in at <https://railway.com> with GitHub.
2. Create a new **Empty Project**. Use its `production` environment for every service below.
3. Allow Railway's GitHub app to access the `travel-mates` repository when asked.

## 3. Add MySQL

1. On the project canvas choose **Add → Database → MySQL**.
2. Rename the service to exactly `MySQL`.
3. Wait until it is running. In **Variables**, check that `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, `MYSQLPASSWORD` and `MYSQLDATABASE` are filled in.
4. Confirm these settings:
   - **Public access / TCP proxy:** off. The backend connects privately.
   - **High availability:** off (a multi-node cluster uses the credit quickly).
   - **Serverless:** off (scale-to-zero makes the first request slow).
   - **Replicas:** 1.
5. Keep the generated credentials. Do not paste a password anywhere public; use **Regenerate** if one is ever exposed. The backend reads the password through a reference, so it picks up the new value automatically.

The database starts empty. Hibernate creates the tables when the backend first starts. Backups and point-in-time recovery need a paid plan, so this database has no backups on the trial.

Railway's MySQL runs a newer version (MySQL 9.x) than the local Docker setup (8.4). If the backend logs show a dialect or authentication error, switch to a MySQL 8.4 image.

## 4. Add Mailpit

1. Choose **Add → Docker Image**, enter `axllent/mailpit:latest` and add it. If the box says "Enter a Docker image from a supported registry", type the name exactly, with no spaces or extra words, and select the suggestion if one appears. Alternatives are `docker.io/axllent/mailpit:latest` or `ghcr.io/axllent/mailpit:latest`.
2. Rename the service to exactly `mailpit`.
3. In **Variables → Raw Editor** paste the following, replacing `YOUR_PASSWORD` (no quotes):

   ```dotenv
   MP_UI_BIND_ADDR=[::]:8025
   MP_SMTP_BIND_ADDR=[::]:1025
   MP_DATABASE=/data/mailpit.db
   MP_MAX_MESSAGES=100
   MP_UI_AUTH=assessor:YOUR_PASSWORD
   ```

   | Variable | Purpose |
   | --- | --- |
   | `MP_UI_BIND_ADDR` | Web inbox on port 8025 |
   | `MP_SMTP_BIND_ADDR` | Mail receiver on port 1025 (used by the backend) |
   | `MP_DATABASE` | Store messages in a file so they survive restarts |
   | `MP_MAX_MESSAGES` | Keep the latest 100 emails |
   | `MP_UI_AUTH` | Username and password for the inbox |

4. Add a **volume** mounted at `/data`. Without it, redeploys delete saved emails.
5. Deploy, then open **Settings → Networking → Generate Domain** and target port **8025**.
6. Open the URL. It must ask for the username `assessor` and your password. A private window must also be asked for the password.
7. Do not add a public domain or TCP proxy for port 1025, and do not set an HTTP health check at `/` (the protected inbox correctly answers 401).

## 5. Deploy the backend

1. Choose **Add → GitHub Repository** and select `khaleda-islam/travel-mates`. Rename the service to exactly `backend`.
2. In **Settings** set:
   - **Branch:** `main`
   - **Root Directory:** `/Backend` (capital B)
   - **Builder:** Dockerfile (detected from `Backend/Dockerfile`)
   - Leave custom build and start commands empty.
   
   The first automatic build may fail before the root directory is set. Fix the setting and deploy again.
3. In **Variables → Raw Editor** paste this, replacing only `PASTE_YOUR_BASE64_SECRET`:

   ```dotenv
   PORT=8080
   DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}
   DB_USERNAME=${{MySQL.MYSQLUSER}}
   DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
   JWT_SECRET=PASTE_YOUR_BASE64_SECRET
   JWT_TTL_SECONDS=86400
   FRONTEND_URL=https://example.invalid
   SMTP_HOST=${{mailpit.RAILWAY_PRIVATE_DOMAIN}}
   SMTP_PORT=1025
   SMTP_AUTH=false
   SMTP_STARTTLS=false
   MAIL_FROM=noreply@onetrip.example
   ```

   The `${{...}}` entries are Railway references, so type them as written. Do not use the `MYSQL_URL` variable for `DB_URL`: Spring needs a `jdbc:mysql://...` URL. `FRONTEND_URL` is a temporary placeholder that you replace in section 7.
4. In **Settings → Deploy** set **Healthcheck Path** to `/api/v1/health` and the timeout to `300` seconds. Choose restart on failure with a limited number of retries if offered.
5. Deploy and watch **Deployments → logs** until the build succeeds and the log shows `Started OneTripApplication`.
6. Open **Settings → Networking → Generate Domain**, target port **8080**, and copy the URL.
7. Open `https://YOUR_BACKEND_DOMAIN/api/v1/health`. Expect:

   ```json
   {"status":"UP"}
   ```

   The endpoint checks database connectivity. SMTP is deliberately not part of readiness. An unauthenticated `GET /api/v1/trips` must return 401.

## 6. Deploy the frontend

1. Choose **Add → GitHub Repository**, select `khaleda-islam/travel-mates` again and rename the service to exactly `frontend`.
2. In **Settings** set **Branch** to `main` and **Root Directory** to `/Frontend`. Leave the build and start commands empty.
3. In **Variables → Raw Editor** paste this with your backend address:

   ```dotenv
   PORT=3000
   HOSTNAME=::
   NEXT_PUBLIC_API_URL=https://YOUR_BACKEND_DOMAIN
   ```

   `NEXT_PUBLIC_API_URL` must be the **public** `https://` backend address, with no `/api/v1` suffix and no trailing slash. A browser cannot reach Railway's private network. The value is compiled into the app at build time, so if the API address ever changes you must redeploy the frontend, and a restart is not enough. Never put database passwords or the JWT secret in this service.
4. In **Settings → Deploy** set the **Healthcheck Path** to `/` with a `300` second timeout, then deploy. The build installs dependencies and downloads Google Fonts, so it takes longer than the backend.
5. Open **Settings → Networking → Generate Domain**, target port **3000**, and copy the URL.
6. Open it and confirm the landing page loads with normal styling.

## 7. Connect the backend to the frontend

1. Open `backend → Variables`.
2. Change `FRONTEND_URL` to the exact frontend address, for example `https://frontend-production-xxxx.up.railway.app`. Use `https://`, with no trailing slash and no path. This one value is used for CORS and for the links in emails and invites.
3. Redeploy the backend and confirm `/api/v1/health` is `UP` again.
4. Do not register accounts before this step. Emails sent with the placeholder address have a wrong link, and there is no resend endpoint, so register fresh demo accounts afterwards.

## 8. Acceptance test

Replace the domains with your own:

```bash
curl -fsS https://YOUR_BACKEND_DOMAIN/api/v1/health
curl -i https://YOUR_BACKEND_DOMAIN/api/v1/trips
curl -I https://YOUR_FRONTEND_DOMAIN
curl -I https://YOUR_MAILPIT_DOMAIN
```

Expect health 200 with `UP`, trips 401, the frontend 200, and Mailpit 401 without credentials. Then check in a browser:

1. In a private window, register `organizer-demo@example.com`.
2. Open the Mailpit URL, log in, open the newest email and follow its verification link. It must point at your frontend, never `localhost` or `example.invalid`.
3. Log in, create a trip, refresh and confirm it persists.
4. Generate an invite and open it in a different browser profile. Register `member-demo@example.com`, verify it through Mailpit, log in and join. Confirm the trip appears.
5. Add an expense on the Budget page and an event on the Calendar page. Confirm balances update.
6. Redeploy the backend and confirm the accounts, trip and events are still there.
7. Check that a logged-in account that is not a member cannot open the trip.

## 9. Photo uploads (optional)

The Photos page uploads files straight from the browser to S3-compatible storage using pre-signed links. Without storage configured, the rest of the app works but photo uploads fail.

To enable them, create an S3-compatible bucket, allow browser uploads from your frontend origin with a CORS rule, then add these backend variables and redeploy the backend:

```dotenv
MEDIA_BUCKET=your-bucket-name
MEDIA_REGION=your-region
MEDIA_ENDPOINT=your-provider-endpoint
MEDIA_ACCESS_KEY=...
MEDIA_SECRET_KEY=...
MEDIA_PUBLIC_BASE_URL=your-public-url
```

Railway's add-service menu also offers a **Bucket** option. The exact values it needs for these variables have not been verified against the backend.

## 10. Keep it available

- Do not delete the MySQL service or its volume while the app is in use.
- Check the remaining trial credit regularly. The app goes offline when credit runs out unless you move to a paid plan.
- Never put credentials in the README, an issue or a screenshot.

## 11. Troubleshooting

| Symptom | Check and fix |
| --- | --- |
| Railway cannot find the repo | Approve Railway's GitHub app for the `travel-mates` repository. |
| Build cannot find a Dockerfile | **Root Directory** must be exactly `/Backend` or `/Frontend` (case-sensitive). Remove custom build or start commands. |
| Frontend build fails on an empty variable | Set `NEXT_PUBLIC_API_URL` before building. |
| Google Fonts download fails | Retry the build. It needs outbound access to Google Fonts. |
| Backend JWT startup error | Set a valid Base64 `JWT_SECRET` that decodes to at least 32 bytes. |
| Database connection refused or access denied | The MySQL service must be running and named exactly `MySQL`. `DB_URL` must start with `jdbc:mysql://`. |
| Database health is DOWN | Read the backend and MySQL logs and confirm the references resolve. |
| Dialect or authentication error on MySQL 9 | Use a MySQL 8.4 image instead. |
| 502 on a domain | The domain targets the wrong port. It must be backend 8080, frontend 3000, Mailpit 8025. |
| Frontend calls `localhost` | Rebuild the frontend after setting `NEXT_PUBLIC_API_URL`, then check the browser Network tab. |
| Browser reports a CORS error | Backend `FRONTEND_URL` must exactly match the frontend address. Redeploy the backend. |
| Registration cannot send email | Check Mailpit is running, `SMTP_HOST` is its private domain, the port is 1025, and auth and TLS are off. |
| Email links point to `localhost` or `example.invalid` | Fix `FRONTEND_URL`, redeploy the backend and register a new email address. |
| Verification fails | Use the newest email. Tokens expire after 24 hours and work once. |
| Everyone is logged out after a deploy | The JWT secret changed. Restore the original value. |
| Invite creation is forbidden | Only the trip organizer can create or revoke invite links. |
| Emails vanish after a Mailpit redeploy | Check the `/data` volume and `MP_DATABASE=/data/mailpit.db`. |
| Services stop unexpectedly | Check the trial credit, service logs and memory usage. |

## 12. Optional local checks before deploying

With JDK 21 selected, in `Backend/`:

```bash
./mvnw verify
```

In `Frontend/`:

```bash
npm ci
npm test
npx tsc --noEmit
npm run lint
npm run build
```

Docker is not needed on your computer to deploy, since Railway builds from GitHub. If Docker Desktop is available, you can test the images from the repository root:

```bash
docker build -t onetrip-backend ./Backend
docker build --build-arg NEXT_PUBLIC_API_URL=https://YOUR_BACKEND_DOMAIN -t onetrip-frontend ./Frontend
```

## References

- [Railway Dockerfiles and build arguments](https://docs.railway.com/builds/dockerfiles)
- [Railway monorepos](https://docs.railway.com/deployments/monorepo)
- [Railway MySQL variables](https://docs.railway.com/databases/mysql)
- [Railway private networking](https://docs.railway.com/networking/private-networking)
- [Railway health checks](https://docs.railway.com/deployments/healthchecks)
- [Mailpit web authentication](https://mailpit.axllent.org/docs/configuration/http/)
- [Mailpit persistent storage](https://mailpit.axllent.org/docs/configuration/email-storage/)
