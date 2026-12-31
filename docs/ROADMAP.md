# QUEUELESS – Development Roadmap

One module at a time. A module is **done** only when its exit check has been
run and passed; until then it stays "Not started" or "In progress" here.
Architecture reference: [ARCHITECTURE.md](ARCHITECTURE.md).

## Status

| # | Module | Status |
|---|---|---|
| 0 | Project setup | Done 2026-12-30 – started on port 8090, connected to MySQL, `/api/health` returned 200 |
| 1 | Database and domain model | Done 2026-12-30 – Flyway created 5 tables on an empty schema, seed rows verified in MySQL, 14 of 14 tests pass |
| 2 | Authentication | Done 2026-12-30 – 39 of 39 tests pass; live HTTP check on port 8090 returned 201, 409, 400, 401, 200, 403 as specified |
| 3 | Customer queue API | Done 2026-12-30 – 68 of 68 tests pass incl. 20-thread race test; live HTTP check matched every expected status and position |
| 4 | Admin queue API | Done 2026-12-30 – 126 of 126 tests pass incl. 10-counter call-next race test; live HTTP check with the seeded admin matched every expected status |
| 5 | Frontend – auth and customer dashboard | Done 2026-12-30 – full customer journey checked in a browser at desktop and 375 px widths against the real backend; 129 backend tests pass (CORS added) |
| 6 | Frontend – admin dashboard | Done 2026-12-30 – admin login, call next, complete, no-show, cancel, filters and statistics checked in a browser; customer screen updated within one polling interval |
| 7 | Manual testing | Done 2026-12-30 – 64 cases executed, 57 passed first run, 7 defects found, fixed and retested (64/64); 137 backend tests pass |
| 8 | API testing (Postman) | Done 2026-12-31 – 68 requests, 244 assertions, 0 failed with Newman on a reset database; rows checked in MySQL; HTML report in `docs/reports/api/` |
| 9 | UI automation (Selenium + TestNG) | Done 2026-12-31 – 35 test runs pass in headless Chrome (smoke: 7); screenshot-on-failure checked with a forced failure; Extent report in `docs/reports/ui/` |
| 10 | Documentation and interview pack | Done 2026-12-31 – README with screenshots, API reference, interview notes, saved reports. Pushed to https://github.com/nmkishore02/QUEUELESS |

Architecture and roadmap documents: written 2026-12-30.

---

## Phase A – Backend

### Module 0 – Project setup
- `git init`, `.gitignore`, folder skeleton.
- Generate the Spring Boot project (Java 21, Maven Wrapper; Web, Security,
  Data JPA, Validation, MySQL driver, Flyway). The Spring Boot version is
  picked from the current stable release at generation time and pinned.
- Create the `queueless` database and a dedicated MySQL user.
- `GET /api/health` endpoint.

**Exit check:** `mvnw spring-boot:run` starts, connects to MySQL, and
`/api/health` returns 200. (Backend runs on port 8090: 8080 and 8081 are used by other applications on this machine.)
**Concepts:** Spring Boot auto-configuration, Maven lifecycle, externalised configuration.

### Module 1 – Database and domain model
- Flyway `V1__init.sql`: `users`, `services`, `tokens`,
  `token_status_history`, `token_sequences`, with constraints and indexes.
- JPA entities, enums, repositories.
- Seed data: sample services and the first admin.

**Exit check:** application starts on an empty schema, Flyway creates all
tables, seed rows are visible in MySQL; repository tests pass.
**Concepts:** ORM mapping, relationships, migrations vs auto-DDL, indexes.

### Module 2 – Authentication
- Register, login, `GET /api/auth/me`.
- BCrypt hashing, JWT issue and validation filter, role-based route rules.
- Bean Validation on request DTOs; global exception handler and error contract.

**Exit check:** via HTTP calls – register 201, duplicate email 409, invalid
input 400 with field errors, login 200 with token, wrong password 401,
protected route without token 401, customer on admin route 403.
**Concepts:** filter chain, stateless auth, hashing vs encryption, DTO validation.

### Module 3 – Customer queue API
- List services with waiting counts.
- Generate token (locked daily sequence, duplicate prevention).
- My tokens, token detail with position and estimated wait, cancel.

**Exit check:** two customers get consecutive numbers; second token for the
same service 409; position updates after the person ahead cancels; cancelling
someone else's token 403; unit tests for position and duplicate rules pass.
**Concepts:** `@Transactional`, pessimistic locking, race conditions, derived vs stored data.

### Module 4 – Admin queue API
- Active tokens list with filters, call next, status updates with the state
  machine, statistics, service management.
- Status history written on every change.

**Exit check:** call-next picks the lowest waiting number; empty queue returns
404; illegal transition 409; history rows match actions; stats match manual counts.
**Concepts:** state machines, aggregate queries, audit trails.

## Phase B – Frontend

### Module 5 – Auth and customer dashboard
- Vite + React project, routing, Axios client with JWT interceptor, auth context.
- Login and registration forms with validation and error display.
- Customer dashboard: service list, generate token, token ticket, live
  position and estimated wait (polling), cancel, token history, toasts.
- `data-testid` on all interactive elements.

**Exit check:** full customer journey in the browser against the real backend,
at desktop and mobile widths; error states shown for each API error.
**Concepts:** component state, effects and cleanup, protected routes, CORS.

### Module 6 – Admin dashboard
- Admin login redirect, active tokens table with filters, call next,
  complete / cancel / no-show, statistics cards.

**Exit check:** admin and customer sessions side by side – admin actions show
on the customer's screen within one polling interval.

## Phase C – Testing

### Module 7 – Manual testing
- Test plan (scope, approach, environment, entry and exit criteria).
- Test cases with ID, preconditions, steps, data, expected result, priority:
  registration and login, token generation, duplicate prevention, position
  validation, cancellation, admin functions, invalid input.
- Execute, record actual results, raise bug reports (steps, expected vs
  actual, severity, priority, evidence), fix, retest.
- Test execution summary report.

**Exit check:** every test case has a recorded result; every bug has a status.
Bug reports will contain only defects actually observed during execution.
**Concepts:** equivalence partitioning, boundary values, severity vs priority, bug life cycle.

### Module 8 – API testing
- Postman collection organised by module, environment file, variables
  chained between requests (token, ids).
- Test scripts per request: status code, body fields, schema, negative cases.
- Database effect verified through follow-up GET requests (and SQL spot checks
  documented in the report).
- Run with Newman, export HTML report.

**Exit check:** whole collection runs green from a clean database in one command.
**Concepts:** HTTP semantics, idempotency, auth headers, contract testing.

### Module 9 – UI automation
- Separate Maven project: Selenium WebDriver, TestNG, ExtentReports.
- Page Object Model, `BaseTest`, config file, explicit waits, screenshot on failure.
- Suites: registration and login, token generation, queue status
  verification, admin operations; `smoke` and `regression` groups in `testng.xml`.

**Exit check:** `mvnw test` runs the suite against the running app and
produces the HTML report; results recorded as they are, including failures.
**Concepts:** locator strategy, waits, POM, TestNG annotations and groups, data providers.

## Phase D – Delivery

### Module 10 – Documentation and interview pack
- README: overview, screenshots, setup, how to run app and each test level.
- API reference, final test reports gathered under `docs/`.
- Interview notes: design decisions and trade-offs, and known limitations.
- Push to GitHub.

**Exit check:** a fresh clone can be set up and run by following the README alone.

---

## Working agreement

1. Before each module: short explanation of what is built and why.
2. Complete files, no fragments.
3. After each module: run the exit check and report the real result.
4. Update the status table only after the exit check passes.

## Out of scope for version 1

WebSocket push updates, SMS or email notifications, multiple counters per
service, password reset, deployment to a cloud host. These are listed so they
are not mistaken for delivered features.
