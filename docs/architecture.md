# Architecture

GitHub renders the diagrams below. To edit one, paste it into https://mermaid.live.

## System overview

The Angular single-page app talks to the Spring Boot REST API over HTTP. Every `/api` request passes the auth interceptor, which checks the login token against the access rules before a controller runs. Controllers check ownership (your own papers, registrations, payments) and use Spring Data JPA repositories to reach MySQL. Uploaded PDFs and receipts are stored on disk in `uploads/`.

```mermaid
flowchart LR
    user([Browser])

    subgraph fe["Frontend container :4200 (nginx)"]
        spa["Angular 21 SPA<br/>standalone components<br/>authInterceptor adds Bearer token"]
    end

    subgraph be["Backend container :8080 (Spring Boot 3.5, Java 21)"]
        direction TB
        auth["AuthInterceptor<br/>TokenService + AccessRules<br/>(401 / 403)"]
        ctrl["REST controllers<br/>/api/**"]
        own["Ownership checks<br/>RegistrationPricing<br/>PasswordService (BCrypt)"]
        repo["Spring Data JPA<br/>repositories"]
        files["FileController<br/>type + owner checks"]
        docs["springdoc<br/>/swagger-ui.html"]
        auth --> ctrl --> own --> repo
        ctrl --> files
    end

    db[("MySQL 8<br/>cmsdb")]
    disk[["uploads/ volume<br/>papers, receipts"]]

    user --> spa
    spa -- "HTTP JSON<br/>Authorization: Bearer" --> auth
    repo --> db
    files --> disk
    user -. "API docs" .-> docs
```

| Layer | Folder | Notes |
|-------|--------|-------|
| Pages | `frontend/src/app/<page>/` | One standalone component per page; routes in `app.routes.ts`, guards in `guards/` |
| Frontend services | `frontend/src/app/services/` | `AuthService` (current user and token), `authInterceptor`, file upload/download |
| API | `backend/.../controller/` | One controller per resource, all under `/api` |
| Security | `backend/.../security/` | `TokenService` (HMAC-signed tokens), `AccessRules` (who may call what), `AuthInterceptor`, `Ownership` |
| Business rules | `backend/.../service/` | `RegistrationPricing`, `PasswordService` |
| Data | `backend/.../model/`, `repository/` | JPA entities and Spring Data repositories |
| Schema and seed data | `backend/src/main/resources/sql/` | Loaded by MySQL the first time its volume is created |

## Login and a protected request

```mermaid
sequenceDiagram
    actor U as User
    participant A as Angular app
    participant I as AuthInterceptor
    participant C as Controller
    participant D as MySQL

    U->>A: email + password
    A->>C: POST /api/auth/login (public)
    C->>D: find user, check BCrypt hash
    C-->>A: user + signed token
    A->>A: keep token in localStorage

    U->>A: open "My registrations"
    A->>I: GET /api/registrations/user/8<br/>Authorization: Bearer token
    I->>I: verify signature and expiry,<br/>match AccessRules
    alt no or bad token
        I-->>A: 401, app logs out and opens /auth
    else role not allowed
        I-->>A: 403
    else allowed
        I->>C: request + AuthUser
        C->>C: ownership check (own data, or Chair/Admin)
        C->>D: query
        C-->>A: 200 JSON
    end
```

## Database (ER diagram)

Key columns only; the full definitions are in `backend/src/main/resources/sql/01-cms_create.sql` and `05-reviewer_applications.sql`.

```mermaid
erDiagram
    user ||--o{ user_role : has
    role ||--o{ user_role : grants
    user ||--o{ conference : creates
    conference ||--o{ track : has
    user ||--o{ track : chairs
    conference ||--o{ paper : receives
    track ||--o{ paper : groups
    user ||--o{ paper : submits
    paper ||--o{ author : "written by"
    user ||--o{ author : is
    paper ||--o{ paper_keyword : tagged
    keyword ||--o{ paper_keyword : tags
    user ||--o| reviewer : "acts as"
    paper ||--o{ review_assignment : "sent for review"
    reviewer ||--o{ review_assignment : gets
    review_assignment ||--o{ review : produces
    reviewer ||--o{ review : writes
    review ||--o{ review_score : scored
    score_criterion ||--o{ review_score : "measured by"
    paper ||--o{ rebuttal : answered
    user ||--o{ rebuttal : writes
    paper ||--o{ discussion : discussed
    user ||--o{ discussion : posts
    conference ||--o{ event : holds
    event ||--o{ session : contains
    room ||--o{ session : hosts
    user ||--o{ session : chairs
    session ||--o{ schedule : "scheduled as"
    room ||--o{ schedule : "booked for"
    user ||--o{ registration : registers
    conference ||--o{ registration : "attended via"
    registration ||--o{ payment : "paid by"
    user ||--o{ notification : receives
    user ||--o{ email_log : "sent to"
    user ||--o{ log_activity : logs
    user |o--o{ reviewer_application : "decides on"

    user {
        BIGINT user_id PK
        VARCHAR email UK
        VARCHAR password_hash "BCrypt"
        VARCHAR first_name
        VARCHAR last_name
        VARCHAR affiliation
    }
    role {
        INT role_id PK
        VARCHAR role_name "Admin, Chair, Reviewer, Author, User"
    }
    user_role {
        BIGINT user_id PK, FK
        INT role_id PK, FK
    }
    conference {
        BIGINT conference_id PK
        VARCHAR title
        DATE start_date
        DATE submission_deadline
        ENUM status
        BIGINT created_by FK
    }
    track {
        BIGINT track_id PK
        BIGINT conference_id FK
        VARCHAR name
        BIGINT chair_id FK
    }
    paper {
        BIGINT paper_id PK
        BIGINT conference_id FK
        BIGINT track_id FK
        VARCHAR title
        VARCHAR submission_file
        ENUM status "submitted, under_review, accepted, rejected"
        BIGINT submitted_by FK
    }
    author {
        BIGINT author_id PK
        BIGINT paper_id FK
        BIGINT user_id FK
        INT author_order
    }
    keyword {
        INT keyword_id PK
        VARCHAR keyword UK
    }
    paper_keyword {
        BIGINT paper_id PK, FK
        INT keyword_id PK, FK
    }
    reviewer {
        BIGINT reviewer_id PK
        BIGINT user_id FK
        VARCHAR expertise_area
        INT max_papers
    }
    review_assignment {
        BIGINT assignment_id PK
        BIGINT paper_id FK
        BIGINT reviewer_id FK
        DATE due_date
        ENUM status "pending, reviewed, conflict"
    }
    review {
        BIGINT review_id PK
        BIGINT assignment_id FK
        BIGINT reviewer_id FK
        DECIMAL overall_score
        ENUM recommendation "accept, minor/major_revision, reject"
    }
    score_criterion {
        INT criterion_id PK
        VARCHAR name
    }
    review_score {
        BIGINT review_id PK, FK
        INT criterion_id PK, FK
        DECIMAL score
    }
    rebuttal {
        BIGINT rebuttal_id PK
        BIGINT paper_id FK
        BIGINT author_id FK
        TEXT content
    }
    discussion {
        BIGINT discussion_id PK
        BIGINT paper_id FK
        BIGINT participant_id FK
        TEXT message
    }
    event {
        BIGINT event_id PK
        BIGINT conference_id FK
        VARCHAR name
        DATETIME start_time
    }
    room {
        BIGINT room_id PK
        VARCHAR name
        INT capacity
    }
    session {
        BIGINT session_id PK
        BIGINT event_id FK
        BIGINT room_id FK
        BIGINT chair_id FK
        VARCHAR title
    }
    schedule {
        BIGINT schedule_id PK
        BIGINT session_id FK
        BIGINT room_id FK
        DATETIME start_time
    }
    registration {
        BIGINT registration_id PK
        BIGINT user_id FK
        BIGINT conference_id FK
        ENUM registration_type "author, attendee, student"
        BOOLEAN early_bird
        ENUM payment_status "pending, paid, ..."
    }
    payment {
        BIGINT payment_id PK
        BIGINT registration_id FK
        DECIMAL amount "set by the server"
        VARCHAR currency "MYR"
        VARCHAR receipt_file
    }
    notification {
        BIGINT notification_id PK
        BIGINT user_id FK
        TEXT message
    }
    email_log {
        BIGINT email_id PK
        BIGINT recipient_id FK
        BIGINT sent_by FK
        VARCHAR subject
    }
    log_activity {
        BIGINT log_id PK
        BIGINT user_id FK
        VARCHAR action
    }
    reviewer_application {
        BIGINT application_id PK
        VARCHAR email UK
        ENUM status "pending, approved, rejected"
        BIGINT reviewed_by FK
    }
```

## CI/CD pipeline

```mermaid
flowchart LR
    push["Push to<br/>testing branch"] --> env["Write random .env"]
    env --> clean["Cleanup<br/>compose down -v"]
    clean --> be["Build Backend<br/>unit tests + JAR"]
    be --> fe["Frontend<br/>build, ESLint, unit tests<br/>(Dockerfile test stage)"]
    fe --> up["Deploy<br/>compose up --build"]
    up --> e2e["E2E tests<br/>Playwright, mvn -Pe2e"]
    e2e --> hub["Push images<br/>to Docker Hub"]
    be -. fail .-> stop(["Pipeline stops,<br/>nothing pushed"])
    fe -. fail .-> stop
    e2e -. fail .-> stop
    e2e --> allure["Allure report<br/>(always)"]
```
