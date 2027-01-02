# Docker stack check

Run on 2027-01-01 against `main`, Docker Desktop 28.5 (Compose 2.40) on Windows 11.

The check used the repo's `docker-compose.yml`, `backend/Dockerfile` and `frontend/Dockerfile` unchanged. A separate override file (not in the repo) gave the images local names, so nothing was pulled from or pushed to `sinrou0410/*`, and used its own container names, ports and volumes.

## What works

- The backend builds from the jar, starts against MySQL 8.1 and answers on port 8080.
- A new `mysql_data` volume runs the six seed scripts in order; all 26 tables are created, and the seed logins (admin, chair, author, reviewer) work.
- Uploaded files land in the `/uploads` volume.
- The Playwright E2E tests pass against the stack (4 of 4) once the fixes below are in.

## Fixed in the app (not in the Docker files)

| Problem | Fix |
|---------|-----|
| The production build called the API at `http://host.docker.internal:8080`, so the Docker app only worked where that name points at the PC. On this PC the hosts file had an old address, so every login from http://localhost:4200 failed. | `environment.ts` calls port 8080 on the host the page was opened from. Jenkins (`host.docker.internal:4200` → `host.docker.internal:8080`) works exactly as before. |
| CORS refused http://127.0.0.1:4200. | Allowed, next to `localhost:4200` and `host.docker.internal:4200`. |
| A paper could be saved with no file: the wizard's checks never ran and the API accepted it. | The wizard checks everything when you press Submit, and `POST /api/papers` refuses a paper without a file (400). |
| The paper E2E test couldn't find the title and abstract fields after they were given labels, typed the author's name into whichever text boxes came first on the page, and never uploaded a file or checked that the paper was saved, so it could pass without submitting anything. | It finds every field by id, attaches a small PDF, and checks the paper is listed (or fails with the page's own error message). |
| Uploading with Playwright's `setInputFiles` crashes inside `allure-playwright-java` 1.1.0 (it reads a `files` field that Playwright 1.41 no longer sends). | The test attaches the PDF in the page instead. Upgrading the Allure plugin would also fix it. |
| The E2E tests only ran against `host.docker.internal:4200` with Playwright's own Chromium (whose 1.41 build Windows refused to start here). | `-De2e.baseUrl=...` and `-De2e.browserChannel=msedge` (or `chrome`) override them; Jenkins uses neither. |
| The README's `docker-compose up --build -d` fails on a fresh clone: the backend image copies `backend/target/*.jar`, which only exists after a Maven build. | The README builds the jar first. |

## Suggested for the Docker files (not changed)

These belong to the Docker setup, so they're left for whoever owns it.

1. **Refreshing or opening a deep link gives a 404.** *Done on 2027-01-02, with the Docker owner's file changed on request: `frontend/nginx.conf` (which also turns gzip on) and the `COPY` line below. Docker wasn't running then, so it hasn't been checked on a rebuilt image yet.* nginx had no fallback to `index.html`, so http://localhost:4200/admin-dashboard (or a refresh on any page but the home page) showed nginx's 404. The fix: add `frontend/nginx.conf`

   ```nginx
   server {
     listen 80;
     root /usr/share/nginx/html;
     location / {
       try_files $uri $uri/ /index.html;
     }
   }
   ```

   and in `frontend/Dockerfile`, after the `COPY --from=build ...` line:

   ```dockerfile
   COPY nginx.conf /etc/nginx/conf.d/default.conf
   ```

2. **Node 20 in the frontend image.** `npm install` warns that some dev packages need Node 22 or newer (`EBADENGINE`), and Node 20 reached end of life in April 2026. `FROM node:22-alpine AS build` would match.
3. **The backend image needs a jar built first.** A multi-stage `backend/Dockerfile` (build with `maven:3-eclipse-temurin-21`, run on `eclipse-temurin:21-jre`) would make `docker compose up --build` work on a fresh clone and make the image smaller. Jenkins builds the jar first anyway, so this is optional.
4. **Builds need Google Fonts.** The production build downloads the Google Fonts stylesheet to inline it; one build here failed when that download didn't go through, and the retry passed. If Jenkins builds ever fail this way, `"optimization": { "fonts": { "inline": false } }` in the production configuration of `angular.json` stops the download (the page then loads the font itself).
5. Both containers run as root, and the MySQL port is published on every interface (`3307:3306`); `127.0.0.1:3307:3306` would keep it to the PC.
