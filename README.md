# QUEUELESS – Smart Queue Management System

A web application that replaces the physical queue. A customer takes a digital
token, sees their place and estimated wait from their phone, and is told when
it is their turn. Staff run the queue from an admin dashboard.

Built as a full-stack and QA portfolio project: the application, plus manual
test documents, an API test collection and browser automation.

| | |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, Flyway |
| Frontend | React 19, Vite, React Router, Axios |
| Database | MySQL 8 |
| Testing | JUnit 5 + MockMvc, Postman + Newman, Selenium WebDriver + TestNG + ExtentReports |

## Screenshots

| Customer dashboard | Customer is called |
|---|---|
| ![Customer dashboard](docs/screenshots/03-customer-dashboard.png) | ![Called](docs/screenshots/04-customer-called.png) |

| Admin dashboard | Registration validation |
|---|---|
| ![Admin dashboard](docs/screenshots/05-admin-dashboard.png) | ![Validation](docs/screenshots/02-register-validation.png) |

## Features

**Customer**
- Register and log in.
- See the services and how many people are waiting for each.
- Take a token; see token number, position, people ahead and estimated wait.
- The screen updates by itself every 5 seconds and announces "it is your turn".
- Cancel a waiting token. Past tokens are listed as history.

**Admin**
- Today's numbers: waiting, at counter, completed, cancelled, no-show, average wait and service time.
- Call the next customer of a service; mark a called token completed or no-show; cancel a token.
- Filter the token list by service and status.

**Rules the system enforces**
- One active token per customer per service (enforced by a database unique index, not only by code).
- Token numbers never repeat within a service on one day, even under simultaneous requests.
- A token can only move along allowed steps: `WAITING → CALLED → COMPLETED / NO_SHOW`, and `WAITING / CALLED → CANCELLED`.
- Every status change is written to a history table with who made it.
- Customers cannot reach admin functions; one customer cannot see or cancel another's token.

## Test results

| Level | Tool | Size | Last recorded result | Details |
|---|---|---|---|---|
| Unit and integration | JUnit 5, Mockito, MockMvc | 137 tests | 137 passed | `backend/src/test` |
| Manual | Test cases in Markdown | 64 cases | 57 passed first run, 7 defects found and fixed, 64 passed on retest | [docs/manual-testing](docs/manual-testing/) |
| API | Postman, Newman | 68 requests, 244 assertions | 0 failed | [postman](postman/), [report](docs/reports/api/newman-report.html) |
| UI automation | Selenium, TestNG | 35 test runs | 35 passed (Chrome headless) | [automation-tests](automation-tests/), [report](docs/reports/ui/extent-report.html) |

The HTML reports open in a browser after downloading the file.

## Project layout

```
QUEUELESS/
├── backend/            Spring Boot REST API
├── frontend/           React single-page application
├── database/           One-time setup script and test-data reset script
├── postman/            Postman collection, environment, Newman runner
├── automation-tests/   Selenium + TestNG project
└── docs/
    ├── ARCHITECTURE.md       Design, data model, rules
    ├── ROADMAP.md            Build order and what was verified at each step
    ├── INTERVIEW_NOTES.md    Design decisions, trade-offs, likely questions
    ├── api/API_REFERENCE.md  Every endpoint with examples
    ├── manual-testing/       Test plan, test cases, bug reports, execution report
    ├── reports/              Saved Newman and Extent reports
    └── screenshots/
```

## Run it locally

You need Java 21, Node.js 20 or newer, and MySQL 8.

**1. Create the database (once).** Open `database/setup.sql`, replace
`CHANGE_ME` with a password, and run it as a MySQL administrator. It creates
the `queueless` schema and a `queueless_app` user. Tables are created
automatically by Flyway when the backend starts.

**2. Configure the backend (once).** Copy
`backend/application-local.properties.example` to
`backend/application-local.properties` and fill in the database password, a
password for the first admin account, and a JWT secret. This file is
git-ignored.

**3. Start the backend** from the `backend` folder (port 8090):

```powershell
.\mvnw.cmd spring-boot:run
```

**4. Start the frontend** from the `frontend` folder (port 5174):

```powershell
npm install
```

```powershell
npm run dev
```

**5. Open** http://localhost:5174. Register as a customer, or log in as the
admin with the email and password you set in step 2.

## Run the tests

Backend tests (need MySQL; each test rolls back its own data), from `backend`:

```powershell
.\mvnw.cmd test
```

API tests (backend running), from `postman`. See [postman/README.md](postman/README.md):

```powershell
.\run-newman.ps1
```

UI tests (backend and frontend running), from `automation-tests`. See [automation-tests/README.md](automation-tests/README.md):

```powershell
.\mvnw.cmd test
```

The API and UI tests change queue data. Run `database/reset-test-data.sql`
afterwards to return to a clean state.

## Known limitations

- No screen for managing services; the API exists (`/api/admin/services`).
- Updates use polling every 5 seconds, not WebSockets.
- No SMS or email notifications, no password reset.
- Counters are not modelled: an admin can call several customers of one service at the same time.
- Queues are per calendar day in one configured time zone (`APP_ZONE`, default Asia/Kolkata).
- Automated backend tests share the development database instead of a separate test schema.
- UI automation was run on Chrome only.
- Not deployed anywhere; local setup only.
