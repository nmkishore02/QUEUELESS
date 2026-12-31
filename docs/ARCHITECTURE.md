# QUEUELESS – Architecture

Smart Queue Management System: customers take a queue token for a service and
track their position; admins call, complete and cancel tokens and watch queue
statistics.

> Status: the backend (sections 3 to 6) is implemented and tested. The frontend
> (section 7) is implemented for customers and admins; service management has
> an API but no screen. The test deliverables in section 8 are built: see `docs/manual-testing/`, `postman/` and `automation-tests/`. Progress is
> tracked in [ROADMAP.md](ROADMAP.md).

## 1. System overview

```mermaid
flowchart LR
    B[Browser<br/>React SPA :5174] -- "JSON over HTTP<br/>Authorization: Bearer JWT" --> A[Spring Boot REST API :8090]
    A -- "JPA / JDBC" --> D[(MySQL 8 :3306<br/>schema: queueless)]
    P[Postman / Newman] -- API tests --> A
    S[Selenium + TestNG] -- UI tests --> B
```

Three tiers, each independently runnable and testable:

| Tier | Technology | Responsibility |
|---|---|---|
| Presentation | React (Vite), React Router, Axios | Screens, forms, client-side validation, polling for queue status |
| Application | Java 21, Spring Boot (Web, Security, Data JPA, Validation) | Business rules, authentication, REST API |
| Data | MySQL 8, Flyway migrations | Persistent state, integrity constraints, history |

The frontend never talks to the database, and holds no business rules. Every
rule (duplicate prevention, position, allowed status changes) lives in the
backend so that it holds for Postman and Selenium alike.

## 2. Repository layout

```
QUEUELESS/
├── backend/             Spring Boot application (Maven wrapper included)
├── frontend/            React application (Vite)
├── automation-tests/    Selenium + TestNG project (separate Maven project)
├── database/            One-time MySQL setup script (database + app user)
├── postman/             Collection + environment, Newman reports
├── docs/
│   ├── ARCHITECTURE.md
│   ├── ROADMAP.md
│   ├── manual-testing/  Test plan, test cases, bug reports, execution reports
│   └── api/             Endpoint reference
└── README.md
```

The automation suite is a separate project on purpose: it tests the running
application from the outside (black box), like a QA team would, and does not
depend on backend source code.

## 3. Backend architecture

### 3.1 Layers

```
HTTP request
   │
   ▼
Security filter chain   JWT check, role check
   │
   ▼
Controller              HTTP mapping, @Valid on request DTOs, status codes
   │
   ▼
Service                 Business rules, @Transactional boundaries
   │
   ▼
Repository              Spring Data JPA interfaces
   │
   ▼
Entity  ←→  MySQL
```

Rules for the layers:

- Controllers accept and return **DTOs**, never JPA entities. This keeps
  password hashes and internal columns out of responses.
- Services own transactions and throw domain exceptions
  (`ResourceNotFoundException`, `DuplicateTokenException`,
  `InvalidStatusTransitionException`).
- One `@RestControllerAdvice` turns exceptions into a single error shape.

### 3.2 Package structure

```
com.queueless
├── config        SecurityConfig, CorsConfig, data seeding
├── security      JwtService, JwtAuthenticationFilter, UserDetailsService
├── controller    AuthController, ServiceController, TokenController, AdminController
├── service       AuthService, QueueServiceCatalog, TokenService, AdminQueueService, StatsService
├── repository    UserRepository, ServiceRepository, TokenRepository, ...
├── entity        User, ServiceEntity, Token, TokenStatusHistory, TokenSequence
├── dto           request / response records
├── exception     domain exceptions + GlobalExceptionHandler
└── util          token number formatting, clock
```

### 3.3 Authentication and authorisation

- Passwords stored as **BCrypt** hashes.
- Login returns a signed **JWT** (subject = user id, claim = role, expiry).
  The API is stateless: no server session.
- Two roles: `CUSTOMER` and `ADMIN`.
- Public registration always creates a `CUSTOMER`. The first admin is seeded at
  startup from environment variables; there is no public "register as admin".
- Route rules: `/api/auth/**` public, `/api/admin/**` ADMIN only, the rest
  authenticated. A customer can only read or cancel **their own** tokens
  (checked in the service layer, not just by URL).

### 3.4 Error contract

Every error has the same JSON body:

```json
{
  "timestamp": "2026-12-30T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "You already have an active token for this service",
  "path": "/api/tokens",
  "fieldErrors": { "email": "must be a well-formed email address" }
}
```

| Status | When |
|---|---|
| 200 / 201 / 204 | Success / created / no content |
| 400 | Validation failure, malformed body |
| 401 | Missing, invalid or expired JWT; wrong credentials |
| 403 | Authenticated but wrong role, or another user's token |
| 404 | Token, service or user does not exist |
| 409 | Duplicate email, duplicate active token, illegal status change |

A predictable contract is what makes the Postman negative tests meaningful.

## 4. Data model

```mermaid
erDiagram
    USERS ||--o{ TOKENS : takes
    SERVICES ||--o{ TOKENS : "queued for"
    TOKENS ||--o{ TOKEN_STATUS_HISTORY : "audit trail"
    SERVICES ||--o{ TOKEN_SEQUENCES : "daily counter"
    USERS ||--o{ TOKEN_STATUS_HISTORY : "changed by"

    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar phone
        varchar password_hash
        enum role "CUSTOMER, ADMIN"
        datetime created_at
    }
    SERVICES {
        bigint id PK
        varchar name UK
        varchar code UK "prefix, e.g. A"
        varchar description
        int avg_service_minutes
        boolean active
        datetime created_at
    }
    TOKENS {
        bigint id PK
        bigint user_id FK
        bigint service_id FK
        date queue_date
        int sequence_no
        varchar token_number "e.g. A-007"
        enum status
        datetime created_at
        datetime called_at
        datetime completed_at
        datetime cancelled_at
    }
    TOKEN_STATUS_HISTORY {
        bigint id PK
        bigint token_id FK
        enum from_status
        enum to_status
        bigint changed_by FK
        datetime changed_at
        varchar note
    }
    TOKEN_SEQUENCES {
        bigint service_id PK
        date queue_date PK
        int last_sequence
    }
```

The schema is created by **Flyway** versioned SQL scripts
(`V1__init.sql`, ...), not by Hibernate auto-DDL, so the database structure is
explicit, reviewable and repeatable.

## 5. Core business rules

### 5.1 Token lifecycle

```mermaid
stateDiagram-v2
    [*] --> WAITING : customer generates token
    WAITING --> CALLED : admin "call next"
    WAITING --> CANCELLED : customer or admin cancels
    CALLED --> COMPLETED : admin completes
    CALLED --> NO_SHOW : admin marks absent
    CALLED --> CANCELLED : admin cancels
    COMPLETED --> [*]
    CANCELLED --> [*]
    NO_SHOW --> [*]
```

Any change not on this diagram is rejected with **409**. Every accepted change
writes a row to `token_status_history`.

### 5.2 Token number generation

- Queues are per **service per day**. Numbers restart at 1 each day.
- Format: `<service code>-<3-digit sequence>`, e.g. `A-007`.
- The next number comes from `token_sequences`, advanced with a single atomic
  statement (`INSERT ... ON DUPLICATE KEY UPDATE last_sequence = last_sequence + 1`)
  inside the same transaction that inserts the token. MySQL holds the row lock
  until that transaction ends, so two customers clicking at the same instant
  cannot receive the same number. (A separate `SELECT ... FOR UPDATE` followed
  by an insert was rejected: the first token of the day has no row to lock.)
- A unique index on `(service_id, queue_date, sequence_no)` is the last line of
  defence.

### 5.3 Duplicate token prevention

A customer may hold at most **one active token (WAITING or CALLED) per
service**. Enforced twice:

1. Service layer check → friendly 409 message.
2. Database: a generated column that is `1` while the token is active and
   `NULL` otherwise, with a unique index on `(user_id, service_id, active_flag)`.
   MySQL allows many NULLs in a unique index, so finished tokens do not
   collide, but two active ones do. This holds even under concurrent requests.

### 5.4 Queue position and estimated wait

For a WAITING token:

```
position        = (WAITING tokens, same service, same day, lower sequence_no) + 1
estimatedWait   = (position - 1) × service.avg_service_minutes
```

Both are **computed on read**, never stored, so they cannot go stale when
someone ahead cancels. A CALLED token reports position 0 ("it's your turn").
A token still active from an earlier day can never be served, so it is closed
(CANCELLED, with a history note) the next time its owner uses the system.
"Today" is decided by the configured zone (`APP_ZONE`, default `Asia/Kolkata`).
Version 1 uses the configured average per service; using the measured average
from completed tokens is a later enhancement.

### 5.5 Call next

Within one transaction: lock and select the WAITING token with the lowest
`sequence_no` for that service and day, set it to CALLED, stamp `called_at`,
write history. If the queue is empty the API returns 404 with a clear message.

## 6. REST API (planned)

| Method | Path | Role | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | public | Register customer |
| POST | `/api/auth/login` | public | Login, returns JWT |
| GET | `/api/auth/me` | any | Current user profile |
| GET | `/api/services` | any | List active services with waiting count and estimated wait |
| POST | `/api/tokens` | CUSTOMER | Generate token `{serviceId}` |
| GET | `/api/tokens/my` | CUSTOMER | My tokens (active + history) |
| GET | `/api/tokens/{id}` | CUSTOMER (owner) | Token with position and estimated wait |
| PATCH | `/api/tokens/{id}/cancel` | CUSTOMER (owner) | Cancel own token |
| GET | `/api/admin/tokens` | ADMIN | Active tokens, filter by service / status |
| POST | `/api/admin/services/{id}/call-next` | ADMIN | Call next customer |
| PATCH | `/api/admin/tokens/{id}/status` | ADMIN | Complete / cancel / no-show (calling is only via call-next) |
| GET | `/api/admin/tokens/{id}/history` | ADMIN | Every status change of a token, with who made it |
| GET | `/api/admin/stats` | ADMIN | Counts per status, average wait and service time, per service; optional `date` |
| GET | `/api/admin/services` | ADMIN | All services, including inactive |
| POST | `/api/admin/services` | ADMIN | Create a service |
| PUT | `/api/admin/services/{id}` | ADMIN | Edit or deactivate a service |

## 7. Frontend architecture

```
src/
├── api/          Axios instance (base URL, JWT interceptor, 401 handling), endpoint modules
├── context/      AuthContext (user, role, login, logout)
├── routes/       ProtectedRoute, role-based redirects
├── pages/        Login, Register, CustomerDashboard, TokenStatus, AdminDashboard, AdminStats
├── components/   ServiceCard, TokenTicket, QueueTable, StatCard, Toast, ...
└── styles/       design tokens + responsive layout
```

- **Routing:** `/login`, `/register`, `/dashboard` (customer), `/admin` (admin).
  Unauthenticated users are redirected to login; wrong role is redirected to
  their own dashboard.
- **Live queue status:** short-interval polling (about every 5 s) of the token
  endpoint. Simple and reliable; WebSockets are out of scope for version 1.
- **Notifications:** toast messages for every success and every API error,
  using the backend's `message` field.
- **Testability:** every interactive element gets a stable `data-testid`
  attribute. Selenium locators use those instead of fragile CSS or XPath.

## 8. Testing architecture

| Level | Tool | What it proves | Output |
|---|---|---|---|
| Unit / slice | JUnit 5, Mockito | Business rules in services (position, transitions) | Surefire report |
| Manual | Test-case sheets | Functional behaviour end to end, incl. invalid input | Test cases, execution report, bug reports |
| API | Postman, Newman | Each endpoint: status codes, bodies, positive and negative paths, DB effect via follow-up GETs | Collection + HTML report |
| UI automation | Selenium WebDriver, TestNG | Critical user journeys in a real browser | ExtentReports HTML + screenshots on failure |

Automation suite design:

- **Page Object Model** – one class per screen holding locators and actions;
  tests read like user steps.
- `BaseTest` handles driver start and stop; configuration (base URL, browser,
  headless) comes from a properties file.
- **Explicit waits** only, no `Thread.sleep`.
- Test data is created through the API before UI tests, so each test starts
  from a known state and tests do not depend on each other's order.
- `testng.xml` groups: `smoke`, `regression`.

## 9. Local environment

Checked on this machine on 2026-12-30:

| Tool | Found | Note |
|---|---|---|
| JDK | 21.0.12 | OK. `JAVA_HOME` is not set – will be needed for Maven |
| Maven | not installed | Not required: the project will use the Maven Wrapper (`mvnw`) |
| Node / npm | 26.13 / 11.20 | OK |
| MySQL | Server 8.0 installed, Windows service running | `mysql` is not on PATH; Workbench and Shell are installed |
| Chrome | installed | For Selenium |
| Git | 2.56 | Folder is not yet a repository |

Ports: backend `8090` (8080 and 8081 are taken by other local applications; override with `SERVER_PORT`), frontend `5174` (5173 is also taken; the backend's CORS list names this origin, override with `CORS_ALLOWED_ORIGINS`), MySQL `3306`.

Configuration: database credentials, JWT secret and the seeded admin's
credentials are read from environment variables (with a git-ignored local
file for convenience). No secret is committed to the repository.
