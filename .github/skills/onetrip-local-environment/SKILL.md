---
name: onetrip-local-environment
description: "Use when setting up, running, stopping or troubleshooting the Travel Mates project on a developer machine: Java 21, Node, Docker MySQL, Mailpit, JWT_SECRET, backend and frontend start commands, port 3306 conflicts, verification emails, running tests."
---

# Travel Mates local environment (Windows / PowerShell)

Full guide: `DOCS/06_project_setup_guide/06_project_setup_guide.md`. Do not duplicate it; use this as the quick reference.

| Step | Command (from repo root) |
|---|---|
| Prereqs | JDK 21 (`java -version`, `JAVA_HOME`), Node >= 20, Docker Desktop running |
| MySQL 8.4 | `cd Backend; docker compose up -d` (db/user `onetrip`, port 3306; credentials in `Backend/docker-compose.yml`) |
| Mail catcher | `docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit` (inbox `http://localhost:8025`) |
| Backend | `cd Backend; $env:JWT_SECRET = [Convert]::ToBase64String((1..48 \| ForEach-Object { Get-Random -Maximum 256 })); .\mvnw.cmd spring-boot:run` -> `http://localhost:8080/api/v1` |
| Frontend | `cd Frontend; npm install; npm run dev` -> `http://localhost:3000` (optional `.env.local` from `.env.example`) |
| Tests | `cd Backend; .\mvnw.cmd test` (H2, no MySQL needed); `cd Frontend; npm test; npm run lint; npm run build` |

## Known issues
- **Port 3306 in use** (for example Windows service `MySQL80`): stop it from an Administrator PowerShell, or remap the compose port and set `DB_URL`.
- **Backend will not start:** `JWT_SECRET` missing (no default) in that terminal.
- **"Could not send verification email":** no SMTP on `localhost:1025`; the account is already saved and there is no resend endpoint, so start Mailpit and register with a new email.
- `docker compose down -v` deletes all local database data.
- Never commit secrets; do not run git commands as an agent.
