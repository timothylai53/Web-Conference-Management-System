# Test report

Run on 2026-12-31 on `main`, Windows 11, JDK 25 building for Java 21, Node 22.

| Suite | Command | Tests | Passed | Failed |
|-------|---------|-------|--------|--------|
| Backend unit and API tests (JUnit 5, MockMvc) | `cd backend && ./mvnw test` | 96 | 96 | 0 |
| Frontend unit tests (Vitest) | `cd frontend && npm run test:ci` | 41 | 41 | 0 |
| Frontend lint (ESLint, incl. accessibility rules) | `cd frontend && npm run lint` | 0 errors | | 256 warnings * |
| Backend E2E (Playwright) | `cd backend && ./mvnw test -Pe2e` | 4 | not run here † | |

\* All warnings are older patterns that still work: `*ngIf`/`*ngFor` instead of `@if`/`@for`, constructor injection, and `any` types.
† The E2E tests need the whole stack running and Playwright's browsers. Jenkins runs them after deploying and publishes the Allure report (with screenshots) for each build; the last published run passed 4 of 4 (see the README's CI section).

Accessibility and performance results are in [accessibility.md](accessibility.md).

## Backend (96)

The API tests start the Spring MVC layer with mocked repositories, so they need no database.

| Test class | Tests | What it checks |
|------------|-------|----------------|
| `controller.AuthControllerTest` | 7 | Register stores a BCrypt hash and needs a password; login checks the hash, upgrades legacy plain-text seed passwords on first login, rejects wrong or missing passwords with 401 and returns a signed token with the role |
| `controller.UserControllerTest` | 11 | Users never see `password_hash`; listing users is Admin only and rejects missing or forged tokens; profile updates keep the password unless a new one is sent (then hashed); only the owner or an Admin can read or change a profile |
| `controller.PaperControllerTest` | 8 | A paper is always submitted by the logged-in user; authors see, amend and delete only their own papers, reviewers only assigned ones; changing the status keeps the rest of the paper |
| `controller.FileControllerTest` | 7 | Downloads need a login; uploads must really be PDF/PNG/JPEG (checked by content) and are named by type; a paper file is for its owner, the Chair and assigned reviewers, a receipt for its owner and the Chair; only the owner deletes; unreferenced files are Admin only |
| `controller.ReviewAccessTest` | 5 | Reviewers see and submit reviews only for papers assigned to them |
| `controller.DiscussionAccessTest` | 8 | Only the Chair and the paper's assigned reviewers read or post; authors are kept out; the server signs and dates posts; empty messages are refused; only the poster edits; listing everything is for the Chair |
| `controller.ReviewDecisionTest` | 3 | Submitting a review marks the assignment reviewed; the paper is accepted when most reviewers accept; a tie leaves it under review |
| `controller.RegistrationPaymentAccessTest` | 6 | A registration is always for the logged-in user; users list, change and pay only their own registrations and see only their own payments; an Admin sees all payments |
| `controller.RegistrationPricingFlowTest` | 6 | Anyone logged in can see the price list; a new registration is pending and dated by the server; early bird is refused close to the conference; the payment amount comes from the server; an attendee can't mark their own registration paid; no second payment |
| `controller.ReviewerApplicationControllerTest` | 5 | Applications store a hash and never return it; only Admins see or approve them; approving creates the user; a rejection records the logged-in admin |
| `security.AccessRulesTest` | 11 | Which role may call which endpoint; public conference info, login and sign-up; uploaded files are not public; CORS preflight is never blocked; anything unlisted is Admin only |
| `security.TokenServiceTest` | 5 | Signed tokens round-trip; tampered, expired and malformed tokens are rejected |
| `service.RegistrationPricingTest` | 4 | Students pay less; early bird takes 30 off and only 30+ days before the start; "professional" is stored as attendee |
| `model.StatusTest` | 4 | Paper, assignment and recommendation values are stored in the database's spelling, whatever spelling comes in; missing values stay missing |
| `DatabaseInitConfigTest` | 4 | Backend start-up doesn't run the schema scripts (data survives restarts); Docker seeds a new database from the SQL folder; the DB healthcheck pings over TCP; the opt-in reset includes every table |
| `config.OpenApiConfigTest` | 2 | The Swagger docs describe the API and the Bearer login token |

## Frontend (41)

| Spec | Tests | What it checks |
|------|-------|----------------|
| `services/auth.interceptor.spec.ts` | 4 | The token goes to the API only, never to other sites; a rejected token logs out and opens the login page |
| `services/auth.service.spec.ts` | 3 | Uses the configured API address; keeps the token until logout |
| `services/component-http.spec.ts` | 2 | Pages that make their own requests still send the token |
| `services/file-download.service.spec.ts` | 2 | Upload returns the stored name; downloads go through the API with the token |
| `registration-payment/registration-pricing.spec.ts` | 4 | Prices come from the server's list; early bird discount; matches the backend's defaults |
| `registration-payment/registration-payment.spec.ts` | 2 | Shows server prices; lists registrations with the amount paid |
| `auth/auth.spec.ts` | 2 | Keeps the token and opens the right page for the role; wrong password message |
| `conference/conference.spec.ts` | 3 | Loads conferences; the details dialog opens from the keyboard and closes on Escape and on the backdrop |
| `user-profile/user-profile.spec.ts` | 2 | Never sends a password when saving the profile; keeps the role after saving |
| `shared/status.spec.ts` | 3 | Status values and labels match the database |
| `app.spec.ts` | 2 | Header, page outlet and footer render |
| `admin-dashboard/admin-dashboard.spec.ts` | 1 | Lists pending reviewer applications |
| `review-execution/discussion/discussion.spec.ts` | 5 | Loads the paper's thread with names ("You" for your own); posts only the paper and message; skips empty messages; follows the route to another paper; explains a 403 |
| 6 more specs | 6 | Each page or service is created without errors (paper submission, review execution, grading, reviewer dashboard, tracks, session service) |

## Gaps

- The 6 "is created" specs only show that the page starts; their behaviour is covered by the E2E tests at most.
- `ConfEaseBackendApplicationTests` has its only test commented out (it would need a database), so nothing starts the full Spring context outside the E2E run.
