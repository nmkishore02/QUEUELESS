# QUEUELESS – Manual Test Execution Report

| | |
|---|---|
| Cycle | 1 |
| Date | 2026-12-30 |
| Build | Commit `cc7f512` (Modules 0–6); retest on the same code plus the seven fixes |
| Environment | Windows 11, Java 21, MySQL 8, Chromium-based browser |

## How the cases were executed

The cases were executed by an AI coding assistant (Claude) working in this
project: it drove a real browser against the running application, sent the
API requests, and read the database. The "Actual" column in
[TEST_CASES.md](TEST_CASES.md) holds what the application really returned.
They were **not** clicked through by hand by a person. Re-run a sample
yourself before describing this cycle as your own manual execution.

## Summary

| | First run | After retest |
|---|---|---|
| Planned | 64 | 64 |
| Executed | 64 | 64 |
| Passed | 57 | 64 |
| Failed | 7 | 0 |
| Blocked / not run | 0 | 0 |
| Pass rate | 89 % | 100 % |

## By area

| Area | Cases | Passed first run | Failed first run | Defects |
|---|---|---|---|---|
| Registration | 16 | 11 | 5 | BUG-001 to BUG-005 |
| Login and session | 11 | 11 | 0 | |
| Token generation / duplicates | 6 | 5 | 1 | BUG-006 |
| Queue position | 2 | 2 | 0 | |
| Cancellation | 5 | 5 | 0 | |
| Admin operations | 13 | 13 | 0 | |
| Security basics | 3 | 3 | 0 | |
| Invalid requests / resilience | 5 | 4 | 1 | BUG-007 |
| Database verification | 2 | 2 | 0 | |
| Responsive layout | 1 | 1 | 0 | |
| **Total** | **64** | **57** | **7** | **7** |

## Defects

| Severity | Found | Fixed and retested | Open |
|---|---|---|---|
| Critical | 0 | 0 | 0 |
| High | 1 | 1 | 0 |
| Medium | 1 | 1 | 0 |
| Low | 5 | 5 | 0 |

All seven were in input validation on the API; none was reachable through the
web forms, which block these values first. Details: [BUG_REPORTS.md](BUG_REPORTS.md).

## Regression

After the fixes the automated backend suite was run: **137 tests, 0 failures**
(129 existing + 8 new regression tests). The seven failed cases were then
repeated against the restarted server and passed.

## Exit criteria

| Criterion | Met |
|---|---|
| Every planned case executed | Yes |
| No open High or Critical defect | Yes |
| Every fix retested and covered by an automated test | Yes |

## Not covered in this cycle

- Service management (no screen exists).
- Other browsers, real phones, tablets. The customer screens were checked at
  375 px during development, not again in this cycle.
- Session expiry after 60 minutes, and behaviour across midnight.
- Load and performance.
- Some negative API cases (unknown service, another customer's token) were
  not repeated here; they are covered by automated tests and by the Postman collection.

## Observations (not defects)

- The message for a decimal service id is general and does not name the field.
- Queue screens refresh every 5 seconds, so a change can take up to 5 seconds to appear.
