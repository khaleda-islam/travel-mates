# Travel Mates — Project Setup Guide

How to clone Travel Mates and run it on a Windows machine. The commands below were verified against the repository files and a real local setup. Commands are for **PowerShell** unless stated otherwise.

---

## 1. Project Overview

Travel Mates is a private, mobile-first web workspace for group trips: plan, split costs and share photos in one place.

| Part | Technology | Local URL / port |
|---|---|---|
| Backend (`Backend/`) | Java 21, Spring Boot, Spring Security (JWT), Spring Data JPA, Maven wrapper | `http://localhost:8080/api/v1` |
| Frontend (`Frontend/`) | Next.js 16.4, React 19, TypeScript, Tailwind 4, TanStack Query, Axios | `http://localhost:3000` |
| Database | MySQL 8.4 in Docker (`Backend/docker-compose.yml`) | `localhost:3306` |
| Mail catcher (dev only) | Mailpit in Docker | SMTP `1025`, inbox `http://localhost:8025` |

Other folders: `DOCS/` (course documents), `specs/` (specifications), `Design/`, `Diagrams/`.

Currently implemented: registration, email verification, login (JWT), trip creation and trip listing/detail with membership checks. Budget, calendar and photos pages exist only as routes (**Needs confirmation** whether they have working content).

---

## 2. Prerequisites

| # | Tool | Required version | Install | Check |
|---|---|---|---|---|
| 1 | Git | any recent | https://git-scm.com/downloads | `git --version` |
| 2 | JDK | **21** | https://adoptium.net or `winget install EclipseAdoptium.Temurin.21.JDK` | `java -version` and `javac -version` |
| 3 | Node.js + npm | Node **20 or later** (tested with v24.13.0, npm 11.9.0) | https://nodejs.org | `node -v`, `npm -v` |
| 4 | Docker Desktop | running engine (tested with 29.4.0) | https://www.docker.com/products/docker-desktop | `docker --version`, `docker info` |
| 5 | IDE (optional) | VS Code or IntelliJ IDEA | https://code.visualstudio.com / https://www.jetbrains.com/idea | n/a |

No paid accounts or API keys are needed for the local setup.

### 2.1 Check Java and `JAVA_HOME`
```powershell
java -version
javac -version
echo $env:JAVA_HOME
```
Success: both report version 21 and `JAVA_HOME` points to a JDK 21 folder (for example `C:\Program Files\Java\jdk-21\jdk-21.0.10`). Confirm it is valid:
```powershell
& "$env:JAVA_HOME\bin\java" -version
```
If `JAVA_HOME` is empty or wrong, set it permanently (replace the path with your JDK folder), then open a new terminal:
```powershell
setx JAVA_HOME "C:\Program Files\Java\jdk-21"
```

### 2.2 Make sure Docker Desktop is running
Start Docker Desktop and wait until it shows "Engine running". Then:
```powershell
docker info
```
Success: a `Server:` section with details. If you see `failed to connect to the docker API ... dockerDesktopLinuxEngine`, Docker Desktop is not running (see Troubleshooting).

---

## 3. Clone the Repository

1. Open PowerShell.
2. Go to the folder where you keep projects (replace the path):
   ```powershell
   cd D:\Projects
   ```
3. Clone:
   ```powershell
   git clone https://github.com/khaleda-islam/travel-mates.git
   ```

Success: a new `travel-mates` folder is created.

---

## 4. Open the Project

```powershell
cd travel-mates
code .
```
`code .` opens VS Code (optional). For IntelliJ, open the `Backend/` folder (or its `pom.xml`) and set the Project SDK to Java 21.

Use **three separate terminals** from here on: (A) backend, (B) frontend, (C) Docker/other commands.

---

## 5. Configure the Environment

### 5.1 Backend (mandatory)
The backend reads settings from environment variables, defined in `Backend/src/main/resources/application.properties`. Local defaults already match the Docker setup, so the **only required variable is `JWT_SECRET`**, which has **no default**; the app will not start without it.

| Variable | Default | Required | Purpose |
|---|---|---|---|
| `JWT_SECRET` | none | **Yes** | Base64 signing key, at least 32 bytes |
| `JWT_TTL_SECONDS` | `86400` | No | Token lifetime (24 hours) |
| `DB_URL` | `jdbc:mysql://localhost:3306/onetrip` | No | JDBC URL |
| `DB_USERNAME` | `onetrip` | No | DB user |
| `DB_PASSWORD` | see `application.properties` / `docker-compose.yml` | No | DB password |
| `FRONTEND_URL` | `http://localhost:3000` | No | CORS origin and link base in emails |
| `MAIL_FROM` | `noreply@onetrip.example` | No | Sender address |
| `SMTP_HOST` / `SMTP_PORT` | `localhost` / `1025` | No | Mail server |

Generate a secret and set it **in the terminal that will run the backend** (Terminal A):
```powershell
$env:JWT_SECRET = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
```
This lasts only for that terminal window; repeat it in every new terminal. **Never commit a real secret.**

### 5.2 Frontend (optional)
The frontend defaults to `http://localhost:8080`. To override, copy the template and edit it:
```powershell
cd Frontend
Copy-Item .env.example .env.local
```
`.env.local` contains `NEXT_PUBLIC_API_URL=http://localhost:8080` (no trailing slash, no `/api/v1`).

---

## 6. Install Dependencies

**Backend:** Maven dependencies are downloaded automatically on the first run of `.\mvnw.cmd` (no manual install; the first run takes a few minutes).

**Frontend** (Terminal B):
```powershell
cd <path-to>\travel-mates\Frontend
npm install
```
Success: `node_modules/` is created without errors. The lockfile `package-lock.json` is present.

---

## 7. Database and External Services Setup

### 7.1 Start MySQL (mandatory)
```powershell
cd <path-to>\travel-mates\Backend
docker compose up -d
docker compose ps
```
- First run downloads the `mysql:8.4` image (about 2 minutes).
- Success: service `mysql` is `Up` with `0.0.0.0:3306->3306/tcp`.
- Wait until MySQL is ready (10–30 seconds):
  ```powershell
  docker compose logs mysql --tail 5
  ```
  Look for `ready for connections`.

The container creates database `onetrip`, user `onetrip` (credentials are in `Backend/docker-compose.yml`) and a persistent volume. There are **no migrations or seed scripts**: `spring.jpa.hibernate.ddl-auto=update` lets Hibernate create the tables automatically when the backend starts.

### 7.2 Start Mailpit (needed for registration)
Registration sends a verification email through SMTP on port 1025. Without a mail server, registration shows "We could not send your verification email" (see Troubleshooting).
```powershell
docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit
```
Success: `docker ps` lists `mailpit`. The inbox is at `http://localhost:8025`.

---

## 8. Run the Project Locally

Start in this order: MySQL (7.1), Mailpit (7.2), backend, frontend.

### 8.1 Backend (Terminal A)
```powershell
cd <path-to>\travel-mates\Backend
$env:JWT_SECRET = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
.\mvnw.cmd spring-boot:run
```
Success indicators in the log:
```
HikariPool-1 - Start completed.
Tomcat started on port 8080 (http)
Started OneTripApplication in ~24 seconds
```
Keep this terminal open.

### 8.2 Frontend (Terminal B)
```powershell
cd <path-to>\travel-mates\Frontend
npm run dev
```
Success: `Next.js 16.4.0 (Turbopack)`, `Local: http://localhost:3000`, `Ready`. Messages such as "Turbopack ... waiting for the filesystem to settle" on the first compile are harmless. Keep this terminal open.

---

## 9. Verify the Installation

1. Open `http://localhost:3000`. You should see "Where to next?" with **Log in** and **Create an account**.
2. API check (Terminal C):
   ```powershell
   curl.exe -i http://localhost:8080/api/v1/trips
   ```
   `401` or `403` means the API is up and requires login.
3. Click **Create an account** and register with a new email (a fake address such as `test1@example.com` works with Mailpit).
4. Open `http://localhost:8025`, open the new email and click the verification link (it opens `/verify-email?token=...` in the frontend), then choose "Verify my email".
5. Go to `/login` and log in.
6. Create a trip at `/trips`.

---

## 10. Run Tests

**Backend** (uses in-memory H2 and test-only settings in `Backend/src/test/resources/application.properties`; MySQL and `JWT_SECRET` are not needed):
```powershell
cd <path-to>\travel-mates\Backend
.\mvnw.cmd test
```
Success: `BUILD SUCCESS`.

**Frontend** (Jest + React Testing Library):
```powershell
cd <path-to>\travel-mates\Frontend
npm test
npm run lint
npm run build
```

---

## 11. Common Issues and Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `docker info` shows `failed to connect to the docker API ... dockerDesktopLinuxEngine` | Docker Desktop is not running | Start Docker Desktop, wait for "Engine running", retry. If it will not start: `wsl --update`, check virtualization in BIOS, restart. |
| `docker compose up -d` fails: `ports are not available: exposing port TCP 0.0.0.0:3306` | Another MySQL (for example a Windows service `MySQL80`) already uses port 3306 | Find it: `Get-NetTCPConnection -LocalPort 3306 \| Select-Object -First 1 OwningProcess \| ForEach-Object { Get-Process -Id $_.OwningProcess }`. Then, in **PowerShell as Administrator**: `Stop-Service -Name MySQL80` and optionally `Set-Service -Name MySQL80 -StartupType Manual`. Then `docker compose down` and `docker compose up -d`. Alternative: change the compose mapping to `"3307:3306"` and set `$env:DB_URL = "jdbc:mysql://localhost:3307/onetrip"` (do not commit the compose change). |
| `Set-Service ... Access is denied` | Terminal is not Administrator | Reopen PowerShell with **Run as administrator**. |
| Backend fails on startup mentioning `JWT_SECRET` | Variable not set in this terminal, or key shorter than 32 bytes | Run the `$env:JWT_SECRET = ...` command in the same terminal, then start again. |
| Backend cannot connect to the database | MySQL not running or not ready | `docker compose ps`, then check `docker compose logs mysql --tail 5` for `ready for connections`. |
| Registration shows "We could not send your verification email..." | No SMTP server on `localhost:1025`. The account **is saved** before the mail is sent. | Start Mailpit (7.2). Register with a **new** email, or delete the old user (below). There is no resend endpoint. |
| Login says to verify your email | Account is not verified | Open the verification link from the Mailpit inbox. |
| Mailpit error `name "/mailpit" is already in use` | Container exists | `docker start mailpit` |
| `npm` scripts blocked in PowerShell | Execution policy | `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` |
| Maven build/version errors | `Backend/pom.xml` declares Spring Boot 4.1.1 while the specs target 3.x | **Needs confirmation** from the team before changing versions. The backend ran correctly in our setup. |
| `H2 console available ... jdbc:mysql://...` in the log | Misleading Spring DevTools message | Ignore; the database is MySQL. |
| `HikariPool-1 - Thread starvation or clock leap detected` | Computer slept | Ignore. |

**Delete a stuck local user** (local dev database only; table names are not verified, so list them first):
```powershell
cd <path-to>\travel-mates\Backend
docker compose exec mysql mysql -uonetrip -p onetrip -e "SHOW TABLES;"
```
Enter the DB password from `docker-compose.yml` when prompted. **Needs confirmation:** exact table names before running any `DELETE`.

---

## 12. Stop and Restart the Application

| Component | Stop | Start again |
|---|---|---|
| Backend / Frontend | `Ctrl+C` in its terminal | Repeat 8.1 (re-set `JWT_SECRET`) / 8.2 |
| MySQL | `docker compose stop` (keeps data) | `docker compose up -d` (from `Backend/`) |
| Mailpit | `docker stop mailpit` | `docker start mailpit` |

Remove the MySQL container and network but keep data: `docker compose down`.
**Delete all database data:** `docker compose down -v`.

Use the same `JWT_SECRET` value if you want existing login tokens to remain valid; a new secret invalidates them.

---

## 13. Useful Git Commands

Team workflow is Gitflow: `main` (release), `develop` (integration), `feature/US-xxx-<slug>` (one user story per branch).

```powershell
git status                      # changed files
git branch --show-current       # current branch
git branch -a                   # all branches
git fetch                       # get remote updates without merging
git pull                        # update the current branch
git switch develop              # change branch
git switch -c feature/US-xxx-slug   # new branch (replace US-xxx-slug)
git diff                        # unstaged changes
git log --oneline -10           # recent commits
git restore <file>              # discard local changes to a file (cannot be undone)
git stash                       # temporarily shelve changes
git stash pop                   # bring them back
```

---

## 14. Final Checklist

- [ ] Git, JDK 21, Node 20+, npm and Docker Desktop installed and checked
- [ ] `JAVA_HOME` points to JDK 21
- [ ] Repository cloned and opened
- [ ] `npm install` completed in `Frontend/`
- [ ] MySQL running (`docker compose ps` shows `Up`, logs show `ready for connections`)
- [ ] Mailpit running (`http://localhost:8025` opens)
- [ ] `JWT_SECRET` set and backend shows `Started OneTripApplication`
- [ ] Frontend shows `Ready` and `http://localhost:3000` loads
- [ ] `curl.exe -i http://localhost:8080/api/v1/trips` returns 401/403
- [ ] Registered, verified by email, logged in and created a trip
- [ ] `.\mvnw.cmd test` and `npm test` pass
