<img src="frontend/public/assets/logo.png" width="96" alt="ScholarSync logo" />

# ScholarSync — Conference Management System

A full-stack platform for running academic conferences. It covers paper submission, reviewer assignment and scoring, rebuttals, scheduling, room and session management, and paid registration. A Jenkins pipeline builds, tests and publishes it as versioned Docker images.

> **Team project:** built by a team of 8 for STIWK2124 at Universiti Utara Malaysia. I was the team lead.
> 📺 [Video presentation](https://youtu.be/k4AKBp7g1rQ)

<p align="center">
  <img width="49%" src="docs/screenshots/style-a-home.png" alt="Home page" />
  <img width="49%" src="docs/screenshots/style-a-admin-dashboard.png" alt="Admin dashboard" />
  <img width="49%" src="docs/screenshots/style-a-paper-submissions.png" alt="Paper submissions" />
  <img width="49%" src="docs/screenshots/style-a-reviewer-dashboard.png" alt="Reviewer dashboard" />
  <img width="49%" src="docs/screenshots/style-a-grading.png" alt="Reviewing a paper" />
  <img width="49%" src="docs/screenshots/style-a-schedule.png" alt="Conference schedule" />
</p>

## Features

| Role | What they can do |
| --- | --- |
| **Author** | Register, submit papers through a step-by-step form (details, co-authors, files, keywords), track review status, submit rebuttals, and pay conference registration |
| **Reviewer** | Apply to review, accept assignments, and score papers against configurable criteria |
| **Chair** | Set up conferences and tracks, assign reviewers, and accept or reject submissions |
| **Admin** | Manage users and roles, plus the schedule, sessions, rooms, events, notifications, email logs and activity logs |

## Tech stack

| Part | Technology |
| --- | --- |
| Frontend | Angular 21, TypeScript, Angular Material (tables and the submission stepper), Material Icons, own design tokens in `styles.css`, the ScholarSync logo as the browser-tab icon (`public/favicon.ico`) |
| Backend | Spring Boot (Java), Spring Data JPA, REST API with 27 resource controllers |
| Database | MySQL 8.0 |
| DevOps | Docker, Docker Compose, Jenkins, Docker Hub |
| Testing | Playwright end-to-end tests with Allure reports |
| Hosting | Previously deployed on a DigitalOcean droplet (now offline) |

## CI/CD pipeline (Jenkins)

The pipeline runs on every push to the `testing` branch.

#### 1. Pipeline Stages (Build #93)


<img width="1858" height="944" alt="image" src="docs/screenshots\6f827891-8de3-49fb-bc6f-b4e5d187fc85.jpg" />


| Stage              | Action                                            | Result    |
| ------------------ | ------------------------------------------------- | --------- |
| Checkout SCM       | Pulls the latest code from GitHub.                | ✅ Success |
| Cleanup            | Wipes old Docker containers and volumes.          | ✅ Success |
| Build Backend      | Runs the backend unit tests, then packages the JAR. | ✅ Success |
| Frontend Tests & Build | Builds the `test` stage of `frontend/Dockerfile`: production build, ESLint, then the Angular unit tests. | (new) |
| Deploy             | Spins up the full stack for testing.              | ✅ Success |
| Test               | Runs the Playwright E2E tests (`./mvnw test -Pe2e`). | ✅ Success |
| Push to Docker Hub | Tags and pushes images (v1.0.0 & build-93).       | ✅ Success |

#### 2. Automated E2E Testing (Playwright + Allure)

Unit tests run first and stop the pipeline if any fail; the Playwright tests then simulate real user journeys against the deployed stack.

Running the tests yourself:

| What | Command | Needs |
|------|---------|-------|
| Backend unit tests | `cd backend && ./mvnw test` | nothing else running |
| Backend E2E (Playwright) | `cd backend && ./mvnw test -Pe2e` | the full stack up (`docker-compose up -d`) |
| Frontend unit tests | `cd frontend && npm run test:ci` | nothing else running |
| Frontend lint | `cd frontend && npm run lint` | nothing else running |

ESLint (`frontend/eslint.config.js`) fails the build on errors such as unused code and accessibility problems (unlabelled inputs, mouse-only controls). Templates use the built-in control flow (`@if`, `@for`) and services are injected with `inject()`; the lint rules for both are errors, so the old `*ngIf` and constructor-injection styles don't come back. `any` types and empty functions are errors too: API data is typed with interfaces (for example `scheduling-program/schedule.model.ts`). `alert()` and `prompt()` are errors as well: pages show messages in place (`.form-error` / `.form-success` in `styles.css`, with the server's reason from `shared/server-message.ts`).

The E2E classes live in `backend/src/test/java/.../e2e/` and are skipped by a plain `mvn test`; the `e2e` Maven profile turns them on. They open the app at `http://host.docker.internal:4200` like Jenkins does; if that name doesn't reach your PC, point them elsewhere with `./mvnw test -Pe2e -De2e.baseUrl=http://127.0.0.1:4200`.

The latest results, with what each test class covers, are in [docs/test-report.md](docs/test-report.md).

| Metric           | Details                                           |
|-----------------|--------------------------------------------------|
| Total Test Cases | 4 (Authentication & Paper Submission flow)      |
| Pass Rate        | 100% ✅                                           |
| Tooling          | Integrated with Allure Report for visual trend analysis and debugging |


<img width="1872" height="946" alt="image" src="docs/screenshots\2bcc6418-814f-4b76-b54d-4af521ba81dc.jpg" />


#### 3. Docker Registry & Versioning
After passing all tests, the images are pushed to our Docker Hub repository with semantic versioning and build-specific tags for full traceability.

**Repository:** 
- Frontend: `sinrou0410/confease-frontend`  
- Backend: `sinrou0410/confease-backend`

  
<img width="1896" height="740" alt="image" src="docs/screenshots\ddea21a7-f3ad-4845-8c11-b16899fe46c8.jpg" />


**Strategy:** Dual-tagging with `latest` and `v1.0.0` (or `build-93`) for full traceability.


**How to pull our latest verified build:**

```bash
docker pull sinrou0410/confease-frontend:v1.0.0
docker pull sinrou0410/confease-backend:v1.0.0
```

## Running it

You need:

| Tool | Version | For |
|------|---------|-----|
| Docker Desktop (with Compose) | any recent | the whole stack in containers |
| Java (JDK) | 21 or newer | building and running the backend outside Docker (`./mvnw` downloads Maven itself) |
| Node.js | 20.19 or newer (22 LTS works) | the frontend outside Docker |
| MySQL | 8 | only when running the backend outside Docker |

### Secrets: the `.env` file

`docker-compose.yml` reads the database password and the login-token secret from a `.env` file next to it, which git ignores. Create it once:

```bash
cp .env.example .env
```

Then set `MYSQL_ROOT_PASSWORD` (and preferably `APP_AUTH_SECRET`) in `.env`. Compose refuses to start without `MYSQL_ROOT_PASSWORD`. Jenkins writes its own `.env` with random values on each build.

### With Docker

The images and `docker-compose.yml` on `main` are configured for the Jenkins environment, which uses `host.docker.internal` networking.

The frontend reads the backend address from one place:

| File | Used by | API address |
|------|---------|-------------|
| `frontend/src/environments/environment.ts` | `ng build` (Docker image, Jenkins) | Port 8080 on the host the page was opened from: `http://localhost:8080/api` from http://localhost:4200, `http://host.docker.internal:8080/api` in Jenkins |
| `frontend/src/environments/environment.development.ts` | `npm start` / `ng serve`, `ng test` | `http://localhost:8080/api` |

The backend image copies the built jar (as Jenkins does), so build it first:

```bash
cd backend && ./mvnw package -DskipTests && cd ..
docker-compose up --build -d
```

Frontend: http://localhost:4200 · Backend: http://localhost:8080

The frontend image's nginx site (`frontend/nginx.conf`) sends app pages such as `/conference` to `index.html`, so a page can be opened directly or refreshed, and it sends JavaScript, CSS and JSON compressed. [docs/docker-check.md](docs/docker-check.md) has the results of the last full Docker check and suggested fixes for the Docker files.

The database is created and seeded from `backend/src/main/resources/sql/` the first time the `mysql_data` volume is created; after that your data is kept across restarts. To start again from the seed data, run `docker-compose down -v` and then `docker-compose up -d`. See [the SQL folder's README](backend/src/main/resources/sql/README.md) for details and for running without Docker.

### Without Docker (local development)

1. Create and seed the `cmsdb` database in your local MySQL (see [the SQL folder's README](backend/src/main/resources/sql/README.md)).
2. Start the backend on port 8080, pointing it at your MySQL:

   ```bash
   cd backend
   export SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/cmsdb?allowPublicKeyRetrieval=true&useSSL=false'
   export SPRING_DATASOURCE_PASSWORD='your-mysql-password'
   ./mvnw spring-boot:run
   ```

   In PowerShell use `$env:SPRING_DATASOURCE_URL="..."` and `$env:SPRING_DATASOURCE_PASSWORD="..."`, then `.\mvnw spring-boot:run`. The user is `root` unless you set `SPRING_DATASOURCE_USERNAME`.
3. Start the frontend: `cd frontend && npm install && npm start`, then open http://localhost:4200. It talks to `http://localhost:8080/api`.

<details>
<summary>Running the published images one container at a time</summary>

> For local execution, please refer to the "Local Development (Without Jenkins)" section above.

Run all containers listed in docker-compose.yml
```bash
docker-compose up --build -d
```
or 

Step 1: Pull Docker Images
```bash
docker pull sinrou0410/confease-frontend
docker pull sinrou0410/confease-backend
```

Step 2: Run Backend Container
```bash
docker run -d \
  --name confease-backend \
  -p 8080:8080 \
  sinrou0410/confease-backend
```
Backend will be available at:
http://localhost:8080

Step 3: Run Frontend Container
```bash
docker run -d \
  --name confease-frontend \
  -p 4200:80 \
  sinrou0410/confease-frontend
  ```
Frontend will be available at:
http://localhost:4200

Step 4: Verify Running Containers
```bash
docker ps
```
Stop Containers
```bash
docker stop confease-backend confease-frontend
```
Remove Containers
Stop Containers
```bash
docker rm confease-backend confease-frontend
```

</details>

### Demo accounts (seed data)

| Role      | Email                     | Password    |
|-----------|---------------------------|-------------|
| Admin     | admin@scholarsync.com     | admin123    |
| Reviewer  | reviewer@scholarsync.com  | reviewer123 |
| Chair     | chair@scholarsync.com     | chair123    |
| Author    | author@scholarsync.com    | author123   |

### Password storage

- Passwords are stored as BCrypt hashes (`PasswordService`). Register, create user, change password and reviewer applications all hash before saving.
- API responses never contain `password_hash`; it is accepted in request bodies only.
- The seed users in `backend/src/main/resources/sql/` still hold plain-text passwords. Each one is replaced with a hash the first time that user logs in, so the demo logins above keep working.

### Logins and access control

- `POST /api/auth/login` returns a signed token next to the user. The frontend keeps it in `localStorage` and `authInterceptor` sends it as `Authorization: Bearer <token>` on every API call.
- The backend checks the token on every `/api/**` request (`security/AuthInterceptor`). Without a valid token you get **401**; with the wrong role, or someone else's data, **403** with `{"message": "You do not have access to this"}`, so the page can say why. Other refusals (400, 409) also come as `{"message": "..."}`, and error replies never include stack traces. When the frontend gets a 401 it logs out and opens the login page.
- The role comes from the `user_role` table on every request, not from the token, so a role the Admin changes applies straight away and a deleted account's token stops working. When the app opens, it asks `GET /api/auth/me` for the current user, role and a fresh token, so the menus follow a changed role without logging in again.
- Who may call what is one table in `security/AccessRules.java`. Browsing conferences, schedules, tracks and keywords, logging in, registering and applying as a reviewer stay public. Anything not listed there is Admin-only.
- Ownership rules (`security/Ownership.java`): authors only see and change their own papers, registrations and payments; reviewers only see their own assignments and the papers assigned to them; Chair and Admin see everything they manage. The owner of a new paper or registration always comes from the token, never from the request body. The same goes for what hangs off a paper: only the paper's owner changes its author list, keywords and rebuttals (reviewers assigned to the paper can read its rebuttals), and only the reviewer who wrote a review reads, deletes or changes its per-criterion scores (a reviewer's review list holds only their own reviews). Listing all of them at once is for the Chair. Co-authors don't need an account: their name, email and affiliation are stored on the paper's author list. Adding a keyword that already exists (in any letter case) reuses it, and the form then links it to the paper.
- Deleting records: the database keeps rows that others still point at. Deleting one of those (a conference with tracks or papers, a track with papers, a user with papers, and so on) answers `409 Conflict` with what is still using it, for example "This track is still used by papers; move or delete those first", and the page shows that message. Saving something that points at a missing record answers 400. Some rows belong to their parent and go with it: withdrawing a paper removes its author list and keyword links (but a paper already assigned to reviewers can't be withdrawn), deleting a session removes its schedule entries, and deleting a review removes its criterion scores.
- Tokens are signed with `APP_AUTH_SECRET` and last 8 hours (`APP_AUTH_TOKEN_HOURS`). Set the secret to a long random value (for Docker, put `APP_AUTH_SECRET=...` in `.env`; see [the `.env` file](#secrets-the-env-file)). If it is not set, the backend picks a random one at start-up and everyone has to log in again after a restart.

### Uploaded files

- Papers must be PDFs; payment receipts can be PDF, PNG or JPEG. The backend checks the file's first bytes, not its name, and stores it under a random name in `backend/uploads/` (`APP_UPLOAD_DIR` changes the folder).
- The pages upload the file first and then save the paper or payment that names it. If that save is refused or gets no answer, the page takes the upload back (`DELETE /api/files/upload/{filename}`), so no unused file is left behind. A file that a saved paper or payment names always stays.
- Files are not public. The frontend downloads them through `FileDownloadService`, which sends the login token, so a plain link to `/api/files/...` will not work.
- `backend/uploads/` is git-ignored; uploaded papers and receipts never go into the repository.

### Status values

Statuses are MySQL ENUMs, and MySQL rejects any other value. Use the shared constants instead of typing strings:

| Column | Values | Backend | Frontend |
|---|---|---|---|
| `paper.status` | `submitted`, `under_review`, `accepted`, `rejected` | `Status.Paper` | `PaperStatus` |
| `review_assignment.status` | `pending`, `reviewed`, `conflict` | `Status.Assignment` | `AssignmentStatus` |
| `review.recommendation` | `accept`, `minor_revision`, `major_revision`, `reject` | `Status.Recommendation` | `Recommendation` |

The backend constants are in `model/Status.java` and the frontend ones in `src/app/shared/status.ts`. The entity setters convert older spellings ("Under Review", "Completed", "Accepted") to these values. The frontend shows them with `statusLabel()` and compares them with `isStatus()`. When every reviewer of a paper has finished, the majority recommendation decides accepted or rejected; a tie leaves the paper under review for the Chair.

### Registration fees

Registration is for authors with an accepted paper: the Registration page (in the author's menu) sends anyone else back to their papers with the reason (`guards/accepted-paper.guard.ts`). The backend decides the fee (`service/RegistrationPricing.java`); the page only shows it, using `GET /api/registrations/prices`.

| Registration type | Fee |
|---|---|
| `student` | RM 100 |
| `attendee` (shown as "Professional") or `author` | RM 250 |
| Early bird (registered at least 30 days before the conference's `start_date`) | RM 30 off |

- When you register, the server sets you as the owner, the date (`registered_at`) and `pending` status. It also decides whether early bird applies.
- Dietary requirements (optional, up to 255 characters) are saved with the registration in `dietary_requirements` and shown in your registration list. Older databases get the column automatically on the next backend start (`ddl-auto=update`).
- `POST /api/payments` ignores any amount in the request. It charges the fee above in MYR, marks the registration `paid` and refuses a second payment (409). Only the Chair or Admin can change a payment status by hand.
- You can cancel (delete) a registration only while it is unpaid; the page hides Cancel once it is paid and the API answers 409 with a message to contact the Chair about a refund.
- Errors the API raises on purpose (409, 400, 404) carry a `message` field that the pages show.

### Running the backend unit tests

The API tests (`backend/src/test/java/com/webcrafters/confease_backend/controller/`) use MockMvc with mocked repositories, so they need no database. `ConfEaseBackendApplicationTests` starts the whole application against an in-memory H2 database (profile `test`), which catches wiring and query mistakes the sliced tests can't. A plain `./mvnw test` runs them and leaves out the Playwright E2E tests (see [the CI section](#2-automated-e2e-testing-playwright--allure)):

```bash
cd backend
./mvnw test
```

## Screenshots

<details>
<summary>All 28 screens</summary>

| No | Screenshot | Description |
|----|------------|-------------|
| 1  | <img width="700" src="docs/screenshots/style-a-login.png" /> |  Auth-user-profile(sign in)        |
| 2  | <img width="700" src="docs/screenshots\a8ece979-61c7-4499-97e2-6ab7976037b7.jpg" /> |  Auth-user-profile(create account) |
| 3  | <img width="700" src="docs/screenshots\8ca5871d-8d61-41cd-93c9-7597fc88ee3c.jpg" /> |  Auth-user-profile(view & update profile)        |
| 4  | <img width="700" src="docs/screenshots/style-a-admin-dashboard.png" /> |  Admin-dashboard                       |
| 5  | <img width="700" src="docs/screenshots/style-a-conferences.png" /> |  Conference(Main Page)                 |
| 6  | <img width="700" src="docs/screenshots\2741eef5-317f-4a86-a73f-d3286cbf8533.jpg" /> |  Conference(Explore events)        |
| 7  | <img width="700" src="docs/screenshots\978124a1-0e7d-4379-bfee-0587b304ff7d.jpg" /> |  Conference Information (Explore events)  |
| 8  | <img width="700" src="docs/screenshots\857f5637-d30b-43e5-8ca3-22d8fb61a7c4.jpg" /> |  Conference(Edit Conference)  |
| 9  | <img width="700" src="docs/screenshots\4bf834b1-b593-4dd9-b7a4-7bcf73f33ad5.jpg" /> |   Conference(Create New Conference)   | 
| 10 | <img width="700" src="docs/screenshots\40aa93bb-45f7-43fd-a805-8608ed90b0e8.jpg" /> |  Conference(View Tracks)           |
| 11 | <img width="700" src="docs/screenshots\18fff5bd-5c01-4930-af91-cb7f107c0b71.jpg" /> |  Conference(Edit Tracks)           |
| 12 | <img width="700" src="docs/screenshots\5dce2a66-14a8-4df1-ae06-b9f8e2d7d367.jpg" /> |  Conference (Create New Tracks)    |    
| 13 | <img width="700" src="docs/screenshots/style-a-registration.png" /> |  Conference Registration           |
| 14 | <img width="700" src="docs/screenshots\a35ede1a-2624-45ac-8fdc-ad19b2ff688a.jpg"/>  |  Conference Registration (Payment) |
| 15 | <img width="700" src="docs/screenshots\084cf685-6c6a-460f-bc8f-4259f9d3a8cf.jpg" /> |  Conference Registration (Payment-registration) |
| 16 | <img width="700" src="docs/screenshots/style-a-paper-submissions.png" /> |  Paper-submission (main page)          |
| 17 | <img width="700" src="docs/screenshots\f285da32-8394-4d89-8cfc-8f42d8f6d7bf.jpg" /> |  Paper-submission (view paper details) |
| 18 | <img width="700" src="docs/screenshots\f0f440e1-ace7-4f9c-9e4c-7415fbcc12be.jpg" /> |  Paper-submission (submit new paper-select conference)   |
| 19 | <img width="700" src="docs/screenshots\68221a26-a2b3-488d-be4d-77523b9e373e.jpg" /> |  Paper-submission (submit new paper-paper infomation)   |
| 20 | <img width="700" src="docs/screenshots\542e6ad7-88b7-487d-9382-9734a0ff8341.jpg" /> |  Paper-submission (submit new paper-author details)   |
| 21 | <img width="700" src="docs/screenshots\839080a7-930f-4d40-adfc-f17bb1b8ea2b.jpg" /> |  Paper-submission (submit new paper-upload files)   |
| 22 | <img width="700" src="docs/screenshots\01ee2432-4a6e-4536-a82d-b4c4ff3ffea0.jpg" /> |  Paper-submission (submit new paper-keyword/tags)   |
| 23 | <img width="700" src="docs/screenshots/style-a-schedule.png" /> |  Conference Schedule  |
| 24 | <img width="700" src="docs/screenshots\7bfae0e6-f9a3-4a22-8620-fe82e6b3d0b7.jpg" /> |   Session Management  |
| 25 | <img width="700" src="docs/screenshots\325337d1-893c-4818-ad56-deab0f706fd3.jpg" /> |     Room Management                      |
| 26 | <img width="700" src="docs/screenshots\cd855bce-5a24-458a-b350-d886b37e3cde.jpg" /> |   Reviewer Dashboard(Before accepting) |
| 27 | <img width="700" src="docs/screenshots/style-a-grading.png" /> |   Review Paper |
| 27 | <img width="700" src="docs/screenshots/style-a-reviewer-dashboard.png" /> |    Reviewer Dashboard(Accepted)    |
| 28 | <img width="700" src="docs/screenshots/style-a-review-setup.png" /> |  Review setup                          |

</details>

## Architecture and database

[docs/architecture.md](docs/architecture.md) has diagrams of the system layers, the login and request flow, the database (ER diagram) and the CI pipeline.

[docs/accessibility.md](docs/accessibility.md) has the Lighthouse results (accessibility and SEO 100 on the public pages) and what was fixed.

## Deployment architecture

The app was hosted on a DigitalOcean droplet (Ubuntu 22.04) with Docker Compose, using images from Docker Hub and MySQL 8.0. The droplet has since been shut down.

<details>
<summary>Deployment screenshots</summary>

<img width="1896" height="857" alt="image" src="docs/screenshots\08705e31-c7ef-494b-8c0d-85da677a20cb.jpg" />

</details>

## API endpoints

With the backend running, interactive API docs are at **http://localhost:8080/swagger-ui.html** (OpenAPI JSON at `/v3/api-docs`). To try protected endpoints there, call `POST /api/auth/login` with a demo account, copy the `token` from the response, click **Authorize** and paste it.

<details>
<summary>All REST endpoints (27 resources)</summary>

All paths below live under `/api` (for example `http://localhost:8080/api/papers`) and, apart from the public ones listed in [Logins and access control](#logins-and-access-control), need an `Authorization: Bearer <token>` header.

#### 1. Auth

| Operation        | HTTP Method | Endpoint        | URL                               | Description                           |
|-----------------|------------|----------------|----------------------------------|---------------------------------------|
| Login           | POST       | /auth/login    | http://localhost:8080/auth/login  | Authenticate a user and return user info (without password) and a login token |
| Register        | POST       | /auth/register | http://localhost:8080/auth/register | Register a new user and assign default "Author" role         |
| Current user    | GET        | /auth/me       | http://localhost:8080/auth/me     | The logged-in user with the role they hold now and a fresh token |

#### 2. Author

| Operation                  | HTTP Method | Endpoint            | URL                                   | Description                                  |
|----------------------------|------------|-------------------|--------------------------------------|----------------------------------------------|
| Get All Authors            | GET        | /author           | http://localhost:8080/author         | Retrieve all authors                          |
| Get Author by ID           | GET        | /author/{id}      | http://localhost:8080/author/{id}    | Retrieve a single author by ID               |
| Get Authors by Paper ID    | GET        | /author/paper/{paperId} | http://localhost:8080/author/paper/{paperId} | Retrieve all authors for a specific paper    |
| Create Author              | POST       | /author           | http://localhost:8080/author         | Add a new author                              |
| Update Author              | PUT        | /author/{id}      | http://localhost:8080/author/{id}    | Update an existing author                     |
| Delete Author              | DELETE     | /author/{id}      | http://localhost:8080/author/{id}    | Delete an author by ID                        |

#### 3. User
| Operation       | HTTP Method | Endpoint     | URL                                | Description            |
|-----------------|------------|-------------|------------------------------------|------------------------|
| Create User     | POST       | /users      | http://localhost:8080/users        | Add a new user         |
| Get All Users   | GET        | /users      | http://localhost:8080/users        | Retrieve all users (passwords are never included) |
| Get User by ID  | GET        | /users/{id} | http://localhost:8080/users/{id}   | Retrieve a user by ID  |
| Update User     | PUT        | /users/{id} | http://localhost:8080/users/{id}   | Update a user; fields left out keep their value, the password changes only when `password_hash` is sent |
| Delete User     | DELETE     | /users/{id} | http://localhost:8080/users/{id}   | Delete a user          |

#### 4. User Roles
| Operation           | HTTP Method | Endpoint           | URL                                    | Description                    |
|--------------------|------------|------------------|----------------------------------------|--------------------------------|
| Create User Role    | POST       | /user-roles      | http://localhost:8080/user-roles       | Add a new user role            |
| Get All User Roles  | GET        | /user-roles      | http://localhost:8080/user-roles       | Retrieve all user roles        |
| Get User Role by ID | GET        | /user-roles/{id} | http://localhost:8080/user-roles/{id}  | Retrieve a user role by ID     |
| Update User Role    | PUT        | /user-roles/{id} | http://localhost:8080/user-roles/{id}  | Update an existing user role   |
| Delete User Role    | DELETE     | /user-roles/{id} | http://localhost:8080/user-roles/{id}  | Delete a user role by ID       |

####  5. Conference
| Operation            | HTTP Method | Endpoint           | URL                                 | Description                            |
|---------------------|------------|------------------|------------------------------------|----------------------------------------|
| Create Conference    | POST       | /conferences     | http://localhost:8080/conferences   | Add a new conference                   |
| Get All Conferences  | GET        | /conferences     | http://localhost:8080/conferences   | Retrieve all conferences               |
| Get Conference by ID | GET        | /conferences/{id}| http://localhost:8080/conferences/{id}| Retrieve a single conference by its ID |
| Update Conference    | PUT        | /conferences/{id}| http://localhost:8080/conferences/{id}| Update an existing conference          |
| Delete Conference    | DELETE     | /conferences/{id}| http://localhost:8080/conferences/{id}| Delete a conference by its ID          |


#### 6. Paper
| Operation        | HTTP Method | Endpoint        | URL                               | Description                     |
|-----------------|------------|----------------|----------------------------------|---------------------------------|
| Create Paper     | POST       | /papers        | http://localhost:8080/papers      | Add a new paper                 |
| Get All Paper    | GET        | /papers        | http://localhost:8080/papers      | Retrieve all paper              |
| Get Paper by ID  | GET        | /papers/{id}   | http://localhost:8080/papers/{id} | Retrieve a single paper by ID   |
| Update Paper     | PUT        | /papers/{id}   | http://localhost:8080/papers/{id} | Update existing paper           |
| Delete Paper     | DELETE     | /papers/{id}   | http://localhost:8080/papers/{id} | Delete a paper by ID            |


#### 7. Notification
| Operation               | HTTP Method | Endpoint           | URL                                 | Description                          |
|-------------------------|------------|------------------|------------------------------------|--------------------------------------|
| Create Notification     | POST       | /notifications   | http://localhost:8080/notifications | Add a new notification               |
| Get All Notification    | GET        | /notifications   | http://localhost:8080/notifications | Retrieve all notification            |
| Get Notification by ID  | GET        | /notifications/{id} | http://localhost:8080/notifications/{id} | Retrieve a single notification by ID |
| Update Notification     | PUT        | /notifications/{id} | http://localhost:8080/notifications/{id} | Update existing notification         |
| Delete Notification     | DELETE     | /notifications/{id} | http://localhost:8080/notifications/{id} | Delete a notification by ID          |


#### 8. Schedule
| Operation           | HTTP Method | Endpoint          | URL                                | Description                     |
|--------------------|------------|-----------------|-----------------------------------|---------------------------------|
| Create Schedule     | POST       | /schedule       | http://localhost:8080/schedule    | Add a new schedule              |
| Get All Schedules   | GET        | /schedule       | http://localhost:8080/schedule    | Retrieve all schedules          |
| Get Schedule by ID  | GET        | /schedule/{id}  | http://localhost:8080/schedule/{id}| Retrieve a single schedule by ID|
| Update Schedule     | PUT        | /schedule/{id}  | http://localhost:8080/schedule/{id}| Update existing schedule        |
| Delete Schedule     | DELETE     | /schedule/{id}  | http://localhost:8080/schedule/{id}| Delete a schedule by ID         |

#### 9. Session
| Operation         | HTTP Method | Endpoint         | URL                               | Description                 |
|------------------|------------|----------------|----------------------------------|-----------------------------|
| Create Session    | POST       | /sessions      | http://localhost:8080/sessions    | Add a new session           |
| Get All Sessions  | GET        | /sessions      | http://localhost:8080/sessions    | Retrieve all sessions       |
| Get Session by ID | GET        | /sessions/{id} | http://localhost:8080/sessions/{id}| Retrieve a session by ID    |
| Update Session    | PUT        | /sessions/{id} | http://localhost:8080/sessions/{id}| Update a session            |
| Delete Session    | DELETE     | /sessions/{id} | http://localhost:8080/sessions/{id}| Delete a session            |

A session must end after it starts (400), and a room can't hold two sessions whose times overlap: the second one is refused with 409 and a message naming the session already there, which the Session Management page shows. Back-to-back sessions are fine. Events and schedule slots must also end after they start, a conference can't end before it starts, and a conference's `created_by` is always the logged-in Chair. A missing id answers 404 on every endpoint, and an update always changes the row named in the URL.

#### 10. Discussion

The reviewers' private discussion of a paper. Only the Chair (and Admin) and the reviewers assigned to that paper can read or post; authors never see it. The server records who posted and when. In the app it opens from **Discuss** on the reviewer dashboard, or **Discussion** on the review setup page, at `/review-execution/discussion/{paperId}`.

| Operation           | HTTP Method | Endpoint         | URL                              | Description                   |
|--------------------|------------|----------------|---------------------------------|-------------------------------|
| Get a Paper's Thread | GET      | /discussions/paper/{paperId} | http://localhost:8080/api/discussions/paper/{paperId} | Messages for one paper, oldest first, with each poster's name |
| Post a Message      | POST       | /discussions    | http://localhost:8080/api/discussions | Body `{ "paper_id": 3, "message": "..." }`; empty messages are refused |
| Get All Discussions | GET        | /discussions    | http://localhost:8080/api/discussions | Every message (Chair/Admin only) |
| Get Discussion by ID| GET        | /discussions/{id}| http://localhost:8080/api/discussions/{id} | One message |
| Edit a Message      | PUT        | /discussions/{id}| http://localhost:8080/api/discussions/{id} | Change the text of your own message |
| Delete a Message    | DELETE     | /discussions/{id}| http://localhost:8080/api/discussions/{id} | Its poster, or the Chair/Admin |

#### 11. Room
| Operation       | HTTP Method | Endpoint     | URL                                | Description                    |
|-----------------|------------|-------------|------------------------------------|--------------------------------|
| Create Room     | POST       | /rooms      | http://localhost:8080/rooms        | Add a new room                 |
| Get All Rooms   | GET        | /rooms      | http://localhost:8080/rooms        | Retrieve all rooms             |
| Get Room by ID  | GET        | /rooms/{id} | http://localhost:8080/rooms/{id}   | Retrieve a room by ID          |
| Update Room     | PUT        | /rooms/{id} | http://localhost:8080/rooms/{id}   | Update an existing room        |
| Delete Room     | DELETE     | /rooms/{id} | http://localhost:8080/rooms/{id}   | Delete a room by ID            |

A room that sessions or schedule entries still use can't be deleted: the API answers `409 Conflict` with the reason (for example "Main Hall is still used by 1 schedule entry; move it to another room first"), and the Room Management page shows it above the form.

#### 12. Email Logs

| Operation            | HTTP Method | Endpoint          | URL                                  | Description                     |
|---------------------|------------|-----------------|-------------------------------------|---------------------------------|
| Create Email Log     | POST       | /email-logs     | http://localhost:8080/email-logs    | Add a new email log             |
| Get All Email Logs   | GET        | /email-logs     | http://localhost:8080/email-logs    | Retrieve all email logs         |
| Get Email Log by ID  | GET        | /email-logs/{id}| http://localhost:8080/email-logs/{id}| Retrieve a single email log by ID |
| Update Email Log     | PUT        | /email-logs/{id}| http://localhost:8080/email-logs/{id}| Update an existing email log    |
| Delete Email Log     | DELETE     | /email-logs/{id}| http://localhost:8080/email-logs/{id}| Delete an email log by ID       |

#### 13. Events

| Operation        | HTTP Method | Endpoint       | URL                                  | Description                     |
|-----------------|------------|---------------|-------------------------------------|---------------------------------|
| Create Event     | POST       | /events       | http://localhost:8080/events        | Add a new event                 |
| Get All Events   | GET        | /events       | http://localhost:8080/events        | Retrieve all events             |
| Get Event by ID  | GET        | /events/{id}  | http://localhost:8080/events/{id}   | Retrieve a single event by ID   |
| Update Event     | PUT        | /events/{id}  | http://localhost:8080/events/{id}   | Update an existing event        |
| Delete Event     | DELETE     | /events/{id}  | http://localhost:8080/events/{id}   | Delete an event by ID           |

#### 14. Files

| Operation      | HTTP Method | Endpoint         | URL                                 | Description                     |
|---------------|------------|-----------------|------------------------------------|---------------------------------|
| Upload File    | POST       | /files/upload   | http://localhost:8080/api/files/upload | Upload a PDF, PNG or JPEG (checked by content); returns the stored file name |
| Serve File     | GET        | /files/{filename}| http://localhost:8080/api/files/{filename} | Download a file: paper files for the owner, Chair and assigned reviewers; receipts for the registration owner and Chair; anything else Admin only |
| Delete File    | DELETE     | /files/{filename}| http://localhost:8080/api/files/{filename} | Delete a file (owner of the paper or registration it belongs to, or Admin) |
| Take Back Upload | DELETE   | /files/upload/{filename} | http://localhost:8080/api/files/upload/{filename} | Delete your latest upload when the paper or payment it was for is refused (the paper and registration pages do this); a file a paper or payment names by then stays |

#### 15. Keywords

| Operation         | HTTP Method | Endpoint       | URL                                  | Description                  |
|------------------|------------|---------------|-------------------------------------|------------------------------|
| Create Keyword    | POST       | /keywords     | http://localhost:8080/keywords      | Add a new keyword            |
| Get All Keywords  | GET        | /keywords     | http://localhost:8080/keywords      | Retrieve all keywords        |
| Get Keyword by ID | GET        | /keywords/{id}| http://localhost:8080/keywords/{id} | Retrieve a single keyword by ID |
| Update Keyword    | PUT        | /keywords/{id}| http://localhost:8080/keywords/{id} | Update an existing keyword   |
| Delete Keyword    | DELETE     | /keywords/{id}| http://localhost:8080/keywords/{id} | Delete a keyword by ID       |

#### 16. Log Activities

| Operation             | HTTP Method | Endpoint            | URL                                         | Description                     |
|----------------------|------------|-------------------|--------------------------------------------|---------------------------------|
| Create Log Activity   | POST       | /log-activities    | http://localhost:8080/log-activities       | Add a new log activity          |
| Get All Log Activities| GET        | /log-activities    | http://localhost:8080/log-activities       | Retrieve all log activities     |
| Get Log Activity by ID| GET        | /log-activities/{id}| http://localhost:8080/log-activities/{id} | Retrieve a single log activity by ID |
| Update Log Activity   | PUT        | /log-activities/{id}| http://localhost:8080/log-activities/{id} | Update an existing log activity |
| Delete Log Activity   | DELETE     | /log-activities/{id}| http://localhost:8080/log-activities/{id} | Delete a log activity by ID     |

#### 17. Paper Keywords

| Operation               | HTTP Method | Endpoint                   | URL                                            | Description                           |
|------------------------|------------|----------------------------|------------------------------------------------|---------------------------------------|
| Create Paper Keyword    | POST       | /paper-keywords            | http://localhost:8080/paper-keywords          | Add a new paper keyword               |
| Get All Paper Keywords  | GET        | /paper-keywords            | http://localhost:8080/paper-keywords          | Retrieve all paper keywords           |
| Get Paper Keyword by ID | GET        | /paper-keywords/{paperId}/{keywordId} | http://localhost:8080/paper-keywords/{paperId}/{keywordId} | Retrieve a single paper keyword by composite ID |
| Update Paper Keyword    | PUT        | /paper-keywords/{paperId}/{keywordId} | http://localhost:8080/paper-keywords/{paperId}/{keywordId} | Update an existing paper keyword      |
| Delete Paper Keyword    | DELETE     | /paper-keywords/{paperId}/{keywordId} | http://localhost:8080/paper-keywords/{paperId}/{keywordId} | Delete a paper keyword by composite ID |

#### 18. Payments

| Operation           | HTTP Method | Endpoint            | URL                                      | Description                     |
|--------------------|------------|-------------------|-----------------------------------------|---------------------------------|
| Create Payment      | POST       | /payments         | http://localhost:8080/payments          | Add a new payment               |
| Get All Payments    | GET        | /payments         | http://localhost:8080/payments          | Retrieve all payments           |
| Get Payment by ID   | GET        | /payments/{id}    | http://localhost:8080/payments/{id}     | Retrieve a single payment by ID |
| Update Payment      | PUT        | /payments/{id}    | http://localhost:8080/payments/{id}     | Update an existing payment      |
| Delete Payment      | DELETE     | /payments/{id}    | http://localhost:8080/payments/{id}     | Delete a payment by ID          |

#### 19. Rebuttals

| Operation           | HTTP Method | Endpoint          | URL                                      | Description                     |
|--------------------|------------|-----------------|-----------------------------------------|---------------------------------|
| Create Rebuttal     | POST       | /rebuttals      | http://localhost:8080/rebuttals         | Add a new rebuttal              |
| Get All Rebuttals   | GET        | /rebuttals      | http://localhost:8080/rebuttals         | Retrieve all rebuttals          |
| Get Rebuttal by ID  | GET        | /rebuttals/{id} | http://localhost:8080/rebuttals/{id}    | Retrieve a single rebuttal by ID|
| Update Rebuttal     | PUT        | /rebuttals/{id} | http://localhost:8080/rebuttals/{id}    | Update an existing rebuttal     |
| Delete Rebuttal     | DELETE     | /rebuttals/{id} | http://localhost:8080/rebuttals/{id}    | Delete a rebuttal by ID         |

#### 20. Registrations

| Operation                     | HTTP Method | Endpoint              | URL                                              | Description                          |
|-------------------------------|------------|----------------------|-------------------------------------------------|--------------------------------------|
| Create Registration           | POST       | /registrations       | http://localhost:8080/registrations            | Add a new registration               |
| Get All Registrations         | GET        | /registrations       | http://localhost:8080/registrations            | Retrieve all registrations           |
| Get Registration by ID        | GET        | /registrations/{id}  | http://localhost:8080/registrations/{id}       | Retrieve a single registration by ID|
| Get Registrations by User ID  | GET        | /registrations/user/{userId} | http://localhost:8080/registrations/user/{userId} | Retrieve registrations for a specific user |
| Update Registration           | PUT        | /registrations/{id}  | http://localhost:8080/registrations/{id}       | Update an existing registration      |
| Delete Registration           | DELETE     | /registrations/{id}  | http://localhost:8080/registrations/{id}       | Delete a registration by ID          |


#### 21. Reviews

| Operation       | HTTP Method | Endpoint     | URL                                | Description                                                                 |
|-----------------|------------|-------------|------------------------------------|-----------------------------------------------------------------------------|
| Create Review   | POST       | /reviews    | http://localhost:8080/reviews      | Add a new review; updates assignment and paper status if applicable        |
| Get All Reviews | GET        | /reviews    | http://localhost:8080/reviews      | Retrieve all reviews                                                        |
| Get Review by ID| GET        | /reviews/{id}| http://localhost:8080/reviews/{id} | Retrieve a review by ID                                                     |
| Update Review   | PUT        | /reviews/{id}| http://localhost:8080/reviews/{id} | Update an existing review                                                   |
| Delete Review   | DELETE     | /reviews/{id}| http://localhost:8080/reviews/{id} | Delete a review by ID                                                       |

#### 22. Review Assignments

| Operation                        | HTTP Method | Endpoint                     | URL                                              | Description                                 |
|----------------------------------|------------|------------------------------|-------------------------------------------------|---------------------------------------------|
| Create Review Assignment          | POST       | /review-assignments          | http://localhost:8080/review-assignments       | Add a new review assignment                |
| Get All Review Assignments        | GET        | /review-assignments          | http://localhost:8080/review-assignments       | Retrieve all review assignments            |
| Get Review Assignment by ID       | GET        | /review-assignments/{id}     | http://localhost:8080/review-assignments/{id}  | Retrieve a review assignment by ID         |
| Get Review Assignments by Reviewer| GET        | /review-assignments/reviewer/{reviewerId} | http://localhost:8080/review-assignments/reviewer/{reviewerId} | Retrieve assignments for a specific reviewer |
| Update Review Assignment          | PUT        | /review-assignments/{id}     | http://localhost:8080/review-assignments/{id}  | Update an existing review assignment       |
| Delete Review Assignment          | DELETE     | /review-assignments/{id}     | http://localhost:8080/review-assignments/{id}  | Delete a review assignment by ID           |

#### 23. Reviewer Applications

| Operation                        | HTTP Method | Endpoint                         | URL                                              | Description                                 |
|----------------------------------|------------|----------------------------------|-------------------------------------------------|---------------------------------------------|
| Submit Reviewer Application      | POST       | /reviewer-applications/submit    | http://localhost:8080/reviewer-applications/submit | Submit a new reviewer application          |
| Get All Pending Applications     | GET        | /reviewer-applications/pending   | http://localhost:8080/reviewer-applications/pending | Retrieve all pending applications (Admin only) |
| Get All Applications             | GET        | /reviewer-applications/all       | http://localhost:8080/reviewer-applications/all | Retrieve all applications (Admin only)     |
| Approve Application              | POST       | /reviewer-applications/approve/{id} | http://localhost:8080/api/reviewer-applications/approve/{id} | Approve a pending application and create user account (the approving admin comes from the token) |
| Reject Application               | POST       | /reviewer-applications/reject/{id} | http://localhost:8080/api/reviewer-applications/reject/{id} | Reject a pending application with reason   |

#### 24. Review Scores

| Operation                        | HTTP Method | Endpoint                     | URL                                              | Description                                 |
|----------------------------------|------------|------------------------------|-------------------------------------------------|---------------------------------------------|
| Get All Review Scores            | GET        | /review-scores               | http://localhost:8080/review-scores            | Retrieve all review scores                  |
| Get Review Score by ID           | GET        | /review-scores/{reviewId}/{criterionId} | http://localhost:8080/review-scores/{reviewId}/{criterionId} | Retrieve a review score by composite ID (review and criterion) |
| Create Review Score              | POST       | /review-scores               | http://localhost:8080/review-scores            | Create a new review score                   |
| Update Review Score              | PUT        | /review-scores/{reviewId}/{criterionId} | http://localhost:8080/review-scores/{reviewId}/{criterionId} | Update an existing review score            |
| Delete Review Score              | DELETE     | /review-scores/{reviewId}/{criterionId} | http://localhost:8080/review-scores/{reviewId}/{criterionId} | Delete a review score by composite ID      |

The grading page scores the criteria the Chair set up (`/score-criteria`), each from 0 to 10, and shows the overall score as a percentage of the maximum. Submitting a review (`POST /reviews`) sends the per-criterion scores in a `scores` list together with an optional confidence (1-5); the server stores them with the review in one transaction, takes the reviewer from the assignment, and refuses scores outside those ranges or for unknown criteria (400).

#### 25. Score Criteria

| Operation                   | HTTP Method | Endpoint            | URL                                      | Description                          |
|------------------------------|------------|-------------------|-----------------------------------------|--------------------------------------|
| Get All Score Criteria       | GET        | /score-criteria   | http://localhost:8080/score-criteria    | Retrieve all score criteria          |
| Get Score Criterion by ID    | GET        | /score-criteria/{id} | http://localhost:8080/score-criteria/{id} | Retrieve a score criterion by ID     |
| Create Score Criterion       | POST       | /score-criteria   | http://localhost:8080/score-criteria    | Create a new score criterion         |
| Update Score Criterion       | PUT        | /score-criteria/{id} | http://localhost:8080/score-criteria/{id} | Update an existing score criterion   |
| Delete Score Criterion       | DELETE     | /score-criteria/{id} | http://localhost:8080/score-criteria/{id} | Delete a score criterion by ID       |

#### 26. Roles

| Operation        | HTTP Method | Endpoint   | URL                           | Description                  |
|-----------------|------------|------------|-------------------------------|------------------------------|
| Get All Roles    | GET        | /roles     | http://localhost:8080/roles   | Retrieve all roles           |
| Get Role by ID   | GET        | /roles/{id} | http://localhost:8080/roles/{id} | Retrieve a role by ID       |
| Create Role      | POST       | /roles     | http://localhost:8080/roles   | Create a new role            |
| Update Role      | PUT        | /roles/{id} | http://localhost:8080/roles/{id} | Update an existing role     |
| Delete Role      | DELETE     | /roles/{id} | http://localhost:8080/roles/{id} | Delete a role by ID         |

#### 27. Tracks

| Operation           | HTTP Method | Endpoint      | URL                              | Description                       |
|--------------------|------------|---------------|---------------------------------|-----------------------------------|
| Get All Tracks      | GET        | /tracks       | http://localhost:8080/tracks    | Retrieve all tracks               |
| Get Track by ID     | GET        | /tracks/{id}  | http://localhost:8080/tracks/{id} | Retrieve a track by ID            |
| Create Track        | POST       | /tracks       | http://localhost:8080/tracks    | Create a new track                |
| Update Track        | PUT        | /tracks/{id}  | http://localhost:8080/tracks/{id} | Update an existing track          |
| Delete Track        | DELETE     | /tracks/{id}  | http://localhost:8080/tracks/{id} | Delete a track by ID              |

</details>

## Team

Built by **Timothy Lai Jun Hong (team lead)**, Adthie Chard A/L Boon, Gee Sin Rou, Nur Alia Najwa binti Jasmi, Fayadh Muhammad, Wan Nur Azimah binti Wan Rahmat, Muhd Afif Afifi bin Musa and Loh Jia Ping.

## References

<details>
<summary>Academic references</summary>


Biel, B., Book, M., Gruhn, V., Peters, D., & Schäfer, C. (2004). Handling backtracking in web applications: A case study of a conference management system. Proceedings of the 30th EUROMICRO Conference, 388–395. https://doi.org/10.1109/EURMIC.2004.1333394

Camilli, M., Guerriero, A., Janes, A., Russo, B., & Russo, S. (2022). Microservices integrated performance and reliability testing. Proceedings of the 3rd ACM/IEEE International Conference on Automation of Software Test, 29–39. https://doi.org/10.1145/3524481.3527233

Di Francesco, P., Lago, P., & Malavolta, I. (2019). Architecting microservices: A systematic mapping study. Journal of Systems and Software, 150, 77–97. https://doi.org/10.1016/j.jss.2019.01.001

Dragoni, N., et al. (2017). Microservices: Yesterday, today, and tomorrow. Present and Ulterior Software Engineering, 195–216. https://doi.org/10.1007/978-3-319-67425-4_12

Eismann, S., et al. (2020). A review of serverless and microservices research. Proceedings of the ACM/SPEC International Conference on Performance Engineering, 165–176. https://doi.org/10.1145/3358960.3379123

Grohmann, J., et al. (2021). Suanming: Explainable prediction of performance degradations in microservice applications. Proceedings of the ACM/SPEC International Conference on Performance Engineering, 165–176. https://doi.org/10.1145/3427921.3450239 

Hatma Suryotrisongko, Jayanto, D. P., & Tjahyanto, A. (2017). Design and development of backend application for public complaint systems using microservice Spring Boot. Procedia Computer Science, 124, 736–743. https://doi.org/10.1016/j.procs.2017.12.212 

Kozak, M. (2023). Analysis of the Spring Boot and Spring Cloud in developing Java cloud applications. Journal of Computer Sciences Institute, 27, 112–120. https://doi.org/10.35784/jcsi.3130

Lafuente, A. L. (2016). Multi-party choreography propagation in RESTful services. Proceedings of the 31st Annual ACM Symposium on Applied Computing, 763–770. https://doi.org/10.1145/2851613.2851619

Memon, K. A., & Xiaoling, X. (2019). Deciphering and analyzing software requirements employing the techniques of natural language processing. ACM International Conference Proceeding Series, 153–156. https://doi.org/10.1145/3325730.3325757

Pahl, C. (2015). Containerization and the PaaS Cloud. IEEE Cloud Computing, 2(3), 24–31. https://doi.org/10.1109/MCC.2015.51

Puranik, B. S., et al. (2025). Containerization in web development: Docker and Kubernetes. Proceedings of the 3rd International Conference on Futuristic Technology, 163–173. https://doi.org/10.5220/0013588700004664

Qu, C., Calheiros, R. N., & Buyya, R. (2018). Auto-scaling web applications in clouds: A taxonomy and survey. ACM Computing Surveys, 51(4), 1–33. https://doi.org/10.1145/3148149

Rodzik, P. (2023). Comparative analysis of selected programming frameworks in terms of their suitability for user authentication and authorization. Journal of Computer Sciences Institute, 27, 104–111. https://doi.org/10.35784/jcsi.3129

Salas-Zárate, M. P., et al. (2015). A systematic mapping study of ontologies for conference management. Journal of Systems and Software, 111, 235–248. https://doi.org/10.1016/j.jss.2015.08.051

Shon, S., et al. (2017). A microservice-based system architecture for a mobile conference application. International Conference on Information Networking (ICOIN), 615–617. https://doi.org/10.1109/ICOIN.2017.7899580 

Swacha, J., & Kulpa, A. (2023). Evolution of popularity and multiaspectual comparison of widely used web development frameworks. Electronics, 12(17), 3563. https://doi.org/10.3390/electronics12173563

Vögler, M., et al. (2016). DIANE: Dynamic IoT application deployment in edge and cloud environments. Proceedings of the 2016 IEEE International Conference on Mobile Service, 113–120. https://doi.org/10.1109/MobServ.2016.27

Wettinger, J., et al. (2014). Integrating cloud application topologies with cloud machine images. Proceedings of the 2014 IEEE/ACM 7th International Conference on Utility and Cloud Computing, 148–155. https://doi.org/10.1109/UCC.2014.23

</details>
