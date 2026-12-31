# QUEUELESS – Manual Test Plan

| | |
|---|---|
| Version under test | Modules 0–6 (commit `cc7f512`) plus the fixes made during this cycle |
| Cycle | 1 (2026-12-30) |
| Related documents | [TEST_CASES.md](TEST_CASES.md), [BUG_REPORTS.md](BUG_REPORTS.md), [TEST_EXECUTION_REPORT.md](TEST_EXECUTION_REPORT.md) |

## 1. Objective

Check that a customer can register, log in, take a token, follow their place in
the queue and cancel, and that an administrator can run the queue, and that
the system rejects wrong input cleanly.

## 2. Scope

**In scope**

| Area | What is checked |
|---|---|
| Registration | Valid sign-up, every validation rule, duplicate email |
| Login and session | Valid and invalid login, logout, page refresh, route protection by role |
| Token generation | Token number, position, estimated wait, duplicate prevention |
| Queue position | Position and wait change when the queue moves, without reloading |
| Cancellation | Confirm dialog, cancel rules for each status |
| Admin | Call next, complete, no-show, cancel, filters, statistics |
| Invalid input | Wrong types, wrong formats, oversized values, sent straight to the API |
| Security basics | Tampered session, script injection in a name, password storage |
| Resilience | Behaviour while the server is down and after it returns |
| Database | Stored rows agree with what the screens show |

**Out of scope for this cycle**

- Service management screen (not built; the API exists and is covered by automated tests).
- Performance and load testing. Concurrency is covered by automated tests, not manually.
- Browsers other than Chromium. Tablets and real phones (only a 375 px emulated width was used).
- Behaviour at the day boundary (queues are per day); covered by automated tests only.
- JWT expiry after 60 minutes (not waited for manually).

## 3. Test approach

| Technique | Where it was used |
|---|---|
| Equivalence partitioning | Valid/invalid classes for each registration field |
| Boundary value analysis | Name length 1/2, password length 7/8 and 72/73, password size in bytes |
| State transition testing | Token statuses WAITING → CALLED → COMPLETED / NO_SHOW / CANCELLED and the moves that must be refused |
| Error guessing / exploratory | Spaces around values, empty strings, decimals for whole numbers, script tags |
| Role-based access testing | Each role opening the other role's pages and API |

Every case is black-box: steps are done through the screens, or through the
API with an HTTP client where the screen cannot send the value (the form
blocks it first). Where it matters the result is confirmed in MySQL.

## 4. Environment

| Item | Value |
|---|---|
| OS | Windows 11 |
| Backend | Spring Boot 4.2.1 on Java 21, `http://localhost:8090` |
| Frontend | React 19 (Vite dev server), `http://localhost:5174` |
| Database | MySQL 8, schema `queueless` |
| Browser | Chromium-based embedded browser, 1024 px wide, plus 375 px emulation |
| API client | curl / browser `fetch` |

## 5. Test data

Reset before the cycle with `database/reset-test-data.sql` (leaves the admin
and the four seeded services).

| Data | Value |
|---|---|
| Services | A Account Opening (15 min), B Cash Deposit (5), C Loan Enquiry (20), D Customer Support (10) |
| Customers | Created during the cycle with emails ending `@test.local` |
| Admin | The seeded admin from `backend/application-local.properties` (never written in these documents) |

## 6. Entry and exit criteria

**Entry:** backend health check returns UP; all automated backend tests pass; database reset.

**Exit:** every planned case executed; no open defect of severity High or
Critical; every fixed defect retested and covered by an automated regression test.

## 7. Defect severity

| Severity | Meaning |
|---|---|
| Critical | Data loss, security hole, or the main flow cannot be used |
| High | A feature fails or the server errors, with no reasonable workaround |
| Medium | Wrong behaviour with a workaround, or wrong data accepted |
| Low | Minor rule mismatch or unclear message |

## 8. Risks

| Risk | Mitigation |
|---|---|
| Tests share the development database | Reset script before each cycle; test emails use `@test.local` |
| Queue screens refresh every 5 seconds, so checks can read too early | Wait up to 9 seconds for the expected value before failing |
| Results depend on the queue date | Whole cycle executed in one day |
