# QUEUELESS – Interview Notes

Short answers to the questions this project is likely to raise. Everything
here is implemented in the repository unless it is marked as a limitation.

## 30-second summary

"QUEUELESS is a queue management system. Customers take a digital token and
see their position and estimated wait live; staff call and close tokens from
an admin dashboard. The backend is Spring Boot with JWT security and MySQL,
the frontend is React. I tested it at four levels: 137 JUnit tests, 64 manual
test cases, a Postman collection with 244 assertions, and 35 Selenium tests.
Testing found seven real defects, which I fixed and covered with regression tests."

## Architecture

**Why three layers (controller → service → repository)?**
Each layer has one job. Controllers translate HTTP; services hold the rules
and transactions; repositories talk to the database. Rules can be tested
without HTTP, and the database can change without touching controllers.

**Why DTOs instead of returning entities?**
Entities mirror tables and include things that must never leave the server
(the password hash). DTOs define exactly what the API exposes, and the API
does not change when a table does.

**Why JWT instead of sessions?**
The server keeps no session state, so any instance can answer any request.
Trade-off: a token cannot be withdrawn before it expires, so it is kept short (60 minutes).

**Why Flyway with `ddl-auto=validate`?**
Schema changes are versioned SQL files in git, applied in order, the same
way on every machine. Hibernate only checks that entities match; it never changes tables.

**Why polling instead of WebSockets?**
A queue moves every few minutes, so a 5-second refresh is enough, and it
needs no extra infrastructure. WebSockets or Server-Sent Events would be the next step at scale.

## The three hard problems

**1. Duplicate tokens.** A customer double-clicks, or two requests arrive
together. A check in code ("does an active token exist?") is not enough: both
requests can pass the check before either saves. The table has a generated
column that is `1` while a token is active and `NULL` otherwise, with a unique
index on (user, service, active flag). The database refuses the second insert,
and the API turns that into a 409. A test fires five simultaneous requests and
asserts exactly one token exists.

**2. Token numbers under concurrency.** "Read the highest number, add one"
gives two customers the same number. Numbers come from a counter row updated
with one atomic statement (`INSERT ... ON DUPLICATE KEY UPDATE last_sequence = last_sequence + 1`).
A test with 20 threads asserts numbers 001 to 020 with no gaps or repeats.

**3. Two admins press "Call next" together.** Both could pick the same
customer. The query that picks the next token locks the row
(`SELECT ... FOR UPDATE`, a pessimistic write lock), so the second admin
waits and then gets the next customer. A test with 10 threads on 6 waiting
tokens asserts 6 different customers are called and 4 calls get "nobody waiting".

## Other design points

- **State machine in one place.** `TokenStatus` knows which moves are legal. Illegal moves return 409.
- **Position is calculated, not stored.** Position = waiting tokens with a lower
  number in the same service and day, plus one. Nothing has to be updated when
  someone ahead leaves, so it cannot go out of date.
- **Audit trail.** Every status change inserts a history row with who did it.
- **One error format.** A `@RestControllerAdvice` class turns every exception into the same JSON shape.
- **Validation in both places.** The form validates for quick feedback; the API
  validates again because the form can be bypassed. (Six of the seven defects were found by bypassing it.)
- **Security details.** BCrypt password hashes; the same login error for an
  unknown email and a wrong password; role checks on the server; ownership
  checks on tokens; React escapes names, so a `<script>` name is shown as text.

## Testing

**Test pyramid in this project**

| Level | Count | Speed | What it is good for |
|---|---|---|---|
| Unit / integration (JUnit, MockMvc) | 137 | seconds | Rules, edge cases, concurrency |
| API (Postman) | 68 requests | 6 seconds | The contract: status codes, bodies, role checks |
| UI (Selenium) | 35 | 2 minutes | The main user journeys in a real browser |
| Manual | 64 cases | hours | Exploring, usability, things not worth automating yet |

Most checks sit at the bottom, where they are fast and stable; few at the top.

**Test design techniques used:** equivalence partitioning and boundary values
(name length 1/2, password 7/8 and 72/73), state-transition testing on token
statuses, role-based access testing, error guessing.

**The best bug (BUG-001).** The password rule said "at most 72 characters".
BCrypt's real limit is 72 *bytes*. A 43-character password with accented
letters is 83 bytes, passed validation, and crashed with a 500. Found by
boundary testing with non-English characters. Fixed with a custom validation
annotation and a regression test.

**Severity vs priority.** Severity is the impact on the system; priority is
how soon it should be fixed. BUG-001 was high severity (server error) and
high priority. A wrong message is low severity, but could be high priority on a login page.

**Selenium framework choices.** Page Object Model; `data-testid` locators;
explicit waits only; test data created through the API; each test independent
with its own browser; a data provider for invalid registrations; smoke and
regression groups; Extent report with a screenshot on failure.

**Why explicit waits and not `Thread.sleep`?** A sleep always waits the full
time and still fails on a slow day. An explicit wait continues the moment the
condition is true and fails with a clear message at the timeout.

**How do Postman tests check the database?** A follow-up `GET` after each
change: the refused cancel left the token `WAITING`; after call-next the next
customer's position dropped by one. The rows were also checked once directly in MySQL.

**Did every test pass first time?** No. Manual testing found seven defects.
The first Newman run had three failed assertions that were mistakes in my test
scripts (for example an unauthenticated request returns 401 before the server
checks the HTTP method). A failing test means "investigate", not always "bug in the application".

## Honest limitations

- No service-management screen (API only); no WebSockets; no notifications by SMS or email; no password reset.
- Counters are not modelled, so several customers of one service can be "called" at once.
- Backend tests use the development database with rollback, not a separate test schema or Testcontainers.
- UI tests ran on Chrome only; no CI pipeline runs the suites automatically.
- The manual test cases were executed with an AI assistant driving the browser; see the execution report.
- Not deployed; no load testing beyond the concurrency tests.

## What I would do next

1. A CI pipeline (GitHub Actions) that runs JUnit, Newman and the smoke suite on every push.
2. Testcontainers so backend tests get a throwaway MySQL.
3. Counters, so each admin serves one customer at a time.
4. Server-Sent Events instead of polling.
5. Cross-browser runs on Selenium Grid.
