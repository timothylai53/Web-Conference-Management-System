# Test report

Run on 2027-01-02 on `main`, Windows 11, JDK 25 building for Java 21, Node 22.

| Suite | Command | Tests | Passed | Failed |
|-------|---------|-------|--------|--------|
| Backend unit, API and full-context tests (JUnit 5, MockMvc, H2) | `cd backend && ./mvnw test` | 170 | 170 | 0 |
| Frontend unit tests (Vitest) | `cd frontend && npm run test:ci` | 162 | 162 | 0 |
| Frontend lint (ESLint, incl. accessibility rules) | `cd frontend && npm run lint` | 0 errors | | 0 warnings * |
| Backend E2E (Playwright) against the Docker stack | `cd backend && ./mvnw test -Pe2e` † | 4 | 4 | 0 |

\* `any` types, empty functions, the old `*ngIf` style, constructor injection and `alert()`/`prompt()` pop-ups are all lint errors, so they can't come back unnoticed.
† The E2E tests need the whole stack running. Jenkins runs them after deploying and publishes the Allure report (with screenshots) for each build. Here they ran against the Docker stack built from this commit with `-De2e.baseUrl=http://127.0.0.1:4200 -De2e.browserChannel=msedge` (this PC's `host.docker.internal` entry was out of date, and Windows blocks Playwright 1.41's bundled Chromium); see [docker-check.md](docker-check.md).

Accessibility and performance results are in [accessibility.md](accessibility.md).

The admin dashboard's stat cards were also checked by hand: logged in as the seed admin against a freshly seeded local MariaDB (with one extra completed conference and one reviewed assignment added), the cards showed 10 users, 2 papers, 1 pending review and 1 active conference, matching `SELECT COUNT(*)` on the database.

Its Notifications and Email Logs panels were checked the same way: the worktree's frontend, served on 127.0.0.1:4200 against the seeded Docker check stack, listed the two seed notifications (message, type, time, "Unread") and the two seed emails (recipient, subject, "Sent", sent time, "—" for not yet delivered). That stack's backend was built before the newest-first change, so the browser showed the seed rows by id; the order itself is covered by `AdminAndChairEndpointsTest`.

The pages moved to the Style A look were checked in a browser at 1280 px and 375 px wide (no sideways page scroll, tables scroll inside their frame, long titles wrap). Docker was off, so the check used a local backend on the seed data in an in-memory H2 database. On the paper submissions page a paper went through all five wizard steps and showed in the list and its details; on the registration page a registration was created and the payment dialog opened. The reviewer pages were checked as a seed reviewer: the dashboard with its assignment, the grading page for that paper and the paper's discussion with the seed messages. The chair pages were checked as the seed chair: the conference list and its details dialog, the conference and track forms, review setup with its three tables, and scheduling (a session added for this week showed on the calendar, which becomes a list of days on a phone; a room with capacity 0 showed the server's reason on the page). The admin dashboard was checked as the seed admin: the four totals, the notifications and both logs, and a reviewer application sent to the local backend, with its reject form opened. The public pages were checked logged out: the home page (navy hero with solid cards, keyboard focus ring visible on navy), the login page with a wrong password and the sign-up view, and the reviewer application with its missing-fields message; the profile page was checked as the seed author, saving a change. Lighthouse 12.8.2 was re-run after the redesign on the production build, with the same local backend: it first found muted text at 4.49:1 on the grey page background, a 19.5 px link in the conference table and the footer jumping down while pages loaded. After those fixes all three public pages score 100 for accessibility, best practices and SEO on mobile and desktop (see [accessibility.md](accessibility.md)). The new footer was checked in the browser (no `#` links left), and the Swagger UI address it links to answers on the local backend without a login. The README screenshots (`docs/screenshots/style-a-*.png`) were taken from the same local setup at 1600 px wide, with headless Microsoft Edge, after adding a pending reviewer application and a session for this week through the API.

## Backend (170)

The API tests start the Spring MVC layer with mocked repositories, so they need no database. `ConfEaseBackendApplicationTests` starts the whole application against an in-memory H2 database (`src/test/resources/application-test.properties`), so it needs no MySQL server either.

| Test class | Tests | What it checks |
|------------|-------|----------------|
| `controller.AuthControllerTest` | 7 | Register stores a BCrypt hash and needs a password; login checks the hash, upgrades legacy plain-text seed passwords on first login, rejects wrong or missing passwords with 401 and returns a signed token with the role |
| `controller.UserControllerTest` | 11 | Users never see `password_hash`; listing users is Admin only and rejects missing or forged tokens; profile updates keep the password unless a new one is sent (then hashed); only the owner or an Admin can read or change a profile |
| `controller.PaperControllerTest` | 10 | A paper is always submitted by the logged-in user and needs its file; authors see, amend and delete only their own papers, reviewers only assigned ones; changing the status keeps the rest of the paper; withdrawing removes its co-authors and keywords first, and a paper already with reviewers can't be withdrawn (409) |
| `controller.FileControllerTest` | 7 | Downloads need a login; uploads must really be PDF/PNG/JPEG (checked by content) and are named by type; a paper file is for its owner, the Chair and assigned reviewers, a receipt for its owner and the Chair; only the owner deletes; unreferenced files are Admin only |
| `controller.ReviewAccessTest` | 6 | Reviewers see, submit and delete reviews only for papers assigned to them |
| `controller.DiscussionAccessTest` | 8 | Only the Chair and the paper's assigned reviewers read or post; authors are kept out; the server signs and dates posts; empty messages are refused; only the poster edits; listing everything is for the Chair |
| `controller.ReviewSubmissionTest` | 4 | A review is saved with each criterion score and the confidence; the reviewer comes from the assignment; scores out of range or for unknown criteria are refused; deleting a review removes its scores first |
| `controller.ReviewScoreAccessTest` | 4 | Only the review's reviewer or the Chair reads or writes its criterion scores; an unknown review is a 400 |
| `controller.RebuttalAccessTest` | 7 | Authors write rebuttals only for their own papers and edit only theirs; the server sets the author and date; the Chair and the paper's reviewers can read them |
| `controller.AuthorAccessTest` | 7 | Co-authors are added, changed and removed only by the paper's owner; details (name, email, affiliation, corresponding author) are stored and returned |
| `controller.PaperKeywordAccessTest` | 4 | Keywords are linked to or removed from a paper only by its owner; only people who can see the paper see its keywords |
| `controller.KeywordControllerTest` | 3 | Keywords are trimmed and reused case-insensitively (200 for an existing one, 201 for a new one); blank or over-long keywords are refused |
| `controller.SessionSchedulingTest` | 4 | A room can't be double-booked (409 naming the clashing session); back-to-back sessions are fine; a session can be moved within its own slot; times must be in order |
| `controller.ConferenceEventScheduleTest` | 5 | Conferences record who created them and can't end before they start; events and schedule entries need their end after their start |
| `controller.CrudServiceControllersTest` | 8 | Tracks, roles and reviewers are updated by the id in the address; a missing one is a 404 with a message; deleting something still in use is a 409 saying what uses it, a link to a missing record is a 400, never a 500; deleting a session removes its schedule entries first |
| `controller.AdminAndChairEndpointsTest` | 8 | Logs, notifications and role assignments are Admin only; notifications and email logs come newest first (by sent time, then id) and activity logs newest first (by time, then id), with the fields the dashboard shows; the Chair sets up rooms and score criteria; edits change the addressed room; a room needs a name and a capacity of at least 1; a room still used by sessions or schedule entries can't be deleted (409 with the reason) |
| `controller.AdminSummaryControllerTest` | 2 | The admin dashboard's counts: all users, all papers, review assignments still pending and conferences not yet completed (upcoming or ongoing); Admin only (401 without a login, 403 for the Chair or an author) |
| `controller.ReviewDecisionTest` | 3 | Submitting a review marks the assignment reviewed; the paper is accepted when most reviewers accept; a tie leaves it under review |
| `controller.RegistrationPaymentAccessTest` | 6 | A registration is always for the logged-in user; users list, change and pay only their own registrations and see only their own payments; an Admin sees all payments |
| `controller.RegistrationPricingFlowTest` | 12 | Anyone logged in can see the price list; a new registration is pending and dated by the server; early bird is refused close to the conference; the payment amount comes from the server; an attendee can't mark their own registration paid; no second payment; dietary requirements are saved trimmed, kept on update and limited to 255 characters; a paid registration can't be cancelled (409 with a message) |
| `controller.ReviewerApplicationControllerTest` | 5 | Applications store a hash and never return it; only Admins see or approve them; approving creates the user; a rejection records the logged-in admin |
| `security.AccessRulesTest` | 11 | Which role may call which endpoint; public conference info, login and sign-up; uploaded files are not public; CORS preflight is never blocked; anything unlisted is Admin only |
| `security.TokenServiceTest` | 5 | Signed tokens round-trip; tampered, expired and malformed tokens are rejected |
| `service.RegistrationPricingTest` | 4 | Students pay less; early bird takes 30 off and only 30+ days before the start; "professional" is stored as attendee |
| `model.StatusTest` | 4 | Paper, assignment and recommendation values are stored in the database's spelling, whatever spelling comes in; missing values stay missing |
| `DatabaseInitConfigTest` | 4 | Backend start-up doesn't run the schema scripts (data survives restarts); Docker seeds a new database from the SQL folder; the DB healthcheck pings over TCP; the opt-in reset includes every table |
| `config.OpenApiConfigTest` | 2 | The Swagger docs describe the API and the Bearer login token |
| `config.CorsConfigTest` | 2 | The API accepts the frontend from localhost, 127.0.0.1 and Jenkins' host.docker.internal, and no other site |
| `PipelineConfigTest` | 1 | The images Jenkins tags and pushes are the ones docker compose builds |
| `ConfEaseBackendApplicationTests` | 4 | The whole application starts (all beans, entity mappings and queries); the discussion query returns one paper's thread oldest first from a real database; the API refuses requests without a login |
| `SchemaScoreColumnsTest` | 2 | The SQL schema's score columns hold a 0-100 overall score and 0-10 criterion scores (Hibernate would otherwise hide a too-small column on start-up) |

## Frontend (162)

The specs run with zone.js, like the app (`src/test-setup.ts` and `src/test-providers.ts`).

| Spec | Tests | What it checks |
|------|-------|----------------|
| `services/auth.interceptor.spec.ts` | 4 | The token goes to the API only, never to other sites; a rejected token logs out and opens the login page |
| `services/auth.service.spec.ts` | 3 | Uses the configured API address; keeps the token until logout |
| `services/component-http.spec.ts` | 2 | Pages that make their own requests still send the token |
| `services/file-download.service.spec.ts` | 2 | Upload returns the stored name; downloads go through the API with the token |
| `registration-payment/registration-pricing.spec.ts` | 4 | Prices come from the server's list; early bird discount; matches the backend's defaults |
| `registration-payment/registration-payment.spec.ts` | 5 | Shows server prices; lists registrations with the amount paid; sends and shows dietary requirements; offers Cancel only before payment |
| `auth/auth.spec.ts` | 4 | Keeps the token and opens the right page for the role; wrong password message, shown in the card as an alert that stays until the next try; after signing up, asks on the page to sign in (no pop-up) |
| `conference/conference.spec.ts` | 6 | Loads conferences; the details dialog opens from the keyboard and closes on Escape and on the backdrop; explains why a conference in use can't be deleted; Edit Details and the empty list's Create New open the conference form |
| `user-profile/user-profile.spec.ts` | 5 | Never sends a password when saving the profile; keeps the role after saving; says on the page that it was saved (and keeps saying it); drops that message once a field is edited again; shows the server's reason on the page when saving fails |
| `shared/status.spec.ts` | 6 | Status values and labels match the database; each stored status gets its badge colour (`statusTone`), whatever its spelling, and anything unknown is neutral |
| `environments/api-url.spec.ts` | 2 | The production build calls the API on the host the page was opened from (localhost, 127.0.0.1, a LAN address or Jenkins' host.docker.internal) |
| `app.spec.ts` | 3 | Header, page outlet and footer render; the footer waits for the first page, so it isn't drawn at the top and then pushed down |
| `admin-dashboard/admin-dashboard.spec.ts` | 16 | The stat cards show the server's counts (no made-up numbers or percentages) and a dash while loading or if the counts can't be loaded; the Notifications, Email Logs and Activity Logs panels list the server's rows (no blank filler rows; activity rows show the user id and the time), say "No notifications yet" / "No emails logged yet" / "No activity yet" only once the server has answered with none, and say so when they couldn't be loaded; lists pending reviewer applications; shows the result of an approval on the page; asks for the rejection reason on the page (no pop-up) and sends it; won't reject without a reason; shows why an approval failed |
| `review-execution/discussion/discussion.spec.ts` | 5 | Loads the paper's thread with names ("You" for your own); posts only the paper and message; skips empty messages; follows the route to another paper; explains a 403 |
| `paper-submission/paper-submission.spec.ts` | 14 | Saves every co-author with their details; links keywords once the paper exists; the conference list shows each start date; explains why a paper can't be withdrawn; won't send a new paper without its file, title or author details and says why on the page; an amendment keeps its file; says on the page when a paper is sent, amended or withdrawn and shows the server's reason when refused (no pop-ups); shows why the author was sent here instead of registration; doesn't offer the unfinished camera-ready upload |
| `review-execution/grading/grading.spec.ts` | 5 | Scores the Chair's criteria out of 100 overall; sends each criterion score and the confidence; needs a recommendation and says so on the page; shows why the server refused the review; says when the paper or assignment couldn't be loaded |
| `review-execution/reviewer-dashboard/reviewer-dashboard.spec.ts` | 2 | Loads the logged-in reviewer's own assignments; opens grading or the discussion |
| `review-setup/review-setup.component.spec.ts` | 5 | Lists papers still needing review with reviewer counts; assigns for 14 days, marks the paper under review and says so on the page; refuses a duplicate or a full reviewer; shows why an assignment failed; confirms a removal on the page (no pop-ups) |
| `tracks/tracks.spec.ts` | 3 | Shows tracks with their conference and filters by conference; deletes only after confirming; explains why a track in use can't be deleted |
| `tracks/track-form.spec.ts` | 2 | A new track starts on the first conference; shows the server's reason when saving fails |
| `conference/conference-form.spec.ts` | 3 | Asks for required fields; shows the server's reason (such as dates in the wrong order); edits load dates for the date inputs and save |
| `scheduling-program/room-manager/room-manager.component.spec.ts` | 3 | Shows why a room was refused and keeps the form; explains why a room in use can't be deleted and scrolls to it; clears after saving |
| `scheduling-program/schedule-view/schedule-view.component.spec.ts` | 3 | Monday-to-Sunday week; a day's sessions in time order with room names; moves a week at a time |
| `scheduling-program/session-creator/session-creator.component.spec.ts` | 3 | Shows why the server refused a session (such as a room clash) and keeps the form; clears after saving; shows why a session couldn't be deleted |
| `reviewer-registration/reviewer-registration.component.spec.ts` | 4 | Checks the passwords first; sends the application without the confirmation and says on the page that it waits for approval; shows the server's reason, as an alert that stays until the next try |
| `layout/header/header.component.spec.ts` | 9 | Login link for visitors; each role sees its own pages; the avatar's tooltip names the user (the name is hidden on laptop-width windows); logout returns to the landing page; on phones the menu button opens and closes the pages list, which also closes after choosing a page and on Escape; visitors get no menu button; the logout button is labelled |
| `layout/footer/footer.component.spec.ts` | 5 | No link goes nowhere (no `href="#"`); the platform links open the app's pages; the logo has its pixel size so the name beside it doesn't move; the copyright line shows the current year; API Documentation opens Swagger UI on the backend, and outside links open in a new tab with `rel="noopener"` |
| `no-raw-colours.spec.ts` | 25 | Every page stylesheet uses only the colour tokens in `styles.css` (no hex, `rgb()` or named colours); the checker itself finds raw colours and ignores tokens and comments; `styles.css` no longer defines the colour names from before Style A; the ink and muted text colours reach 4.5:1 on both page backgrounds (white and the soft grey), with the contrast formula checked against known WCAG values |
| `home-redirect.component.spec.ts` | 1 | Each role lands on its starting page |
| `review-execution/review-execution.spec.ts` | 3 | The review area opens the reviewer dashboard by default and a paper's discussion by its address; the dashboard shows the message the grading page sends back |
| `guards/accepted-paper.guard.spec.ts` | 3 | Lets an author with an accepted paper into registration; otherwise sends them to their papers with the reason (no pop-up), also when the check fails |
| `app.routes.spec.ts` | 2 | The unfinished admin form is gone (its address goes to the conference list); an author already on their papers page still sees why Registration is closed |

## Gaps

- The full-context test uses H2 in MySQL mode, not MySQL itself, so MySQL-only SQL in the `sql/` scripts is only exercised by the Docker stack and the E2E run.
