# QUEUELESS – UI automation (Selenium WebDriver + TestNG)

A separate Maven project that drives the web application in a real browser.

## Structure

```
automation-tests/
├── pom.xml                     Selenium, TestNG, ExtentReports; Surefire runs a suite file
├── testng.xml                  Regression suite: everything
├── testng-smoke.xml            Smoke suite: only the "smoke" group
└── src/test/
    ├── resources/config.properties      URLs, browser, headless, timeout
    └── java/com/queueless/automation/
        ├── core/
        │   ├── Config.java              Reads settings; -Dname=value overrides the file
        │   ├── DriverFactory.java       Starts Chrome or Edge (ThreadLocal driver)
        │   ├── BaseTest.java            New browser before each test, closed after
        │   ├── ApiClient.java           Creates and cleans test data through the REST API
        │   ├── ExtentManager.java       The HTML report
        │   └── TestListener.java        Logs results; screenshot when a test fails
        ├── pages/                       Page objects: Login, Register, CustomerDashboard, AdminDashboard
        └── tests/                       Registration, Login, TokenGeneration, QueueStatus, AdminOperations
```

## What is automated

| Class | Tests | Covers |
|---|---|---|
| `RegistrationTest` | 4 methods, 9 runs | Valid sign-up, empty form, 6 invalid values (data-driven), duplicate email |
| `LoginTest` | 8 | Customer and admin login, wrong password, unknown email, empty form, route protection, logout, customer blocked from admin |
| `TokenGenerationTest` | 6 | First token, position and wait with customers ahead, duplicate prevention, two services, cancel, dismiss cancel |
| `QueueStatusTest` | 4 | Position updates when the customer ahead cancels or is called, "your turn", completed token moves to history |
| `AdminOperationsTest` | 8 | Active list, call next, complete, no-show, dismiss no-show, cancel, disabled call-next, filters |
| **Total** | **35 runs** | 7 of them in the `smoke` group |

## Design decisions

- **Page Object Model.** Tests say what the user does (`dashboard.getToken("B")`);
  page classes know how (`By.cssSelector(...)`). A screen change is fixed in one class.
- **`data-testid` locators.** The front end carries test ids on every element
  the tests touch. They survive changes to styling and wording.
- **Explicit waits only.** `WebDriverWait` polls for a stated condition. There
  is no `Thread.sleep` and no implicit wait. The dashboards redraw every 5
  seconds, so waits also ignore stale-element errors and look again.
- **Test data through the API.** Preconditions (customers, tokens ahead in the
  queue, the admin calling next) are created with HTTP calls, not by clicking.
  The browser is used only for what the test checks.
- **Independent tests.** Each test gets a new browser, new customers with
  unique emails, and starts by cancelling every active token, so tests pass
  alone, together, and in any order.
- **Data-driven test.** One method with a TestNG `@DataProvider` covers six invalid registrations.
- **Groups.** `smoke` for a fast check after a build; `regression` for everything.
- **Reporting.** ExtentReports HTML, with a screenshot attached to any failed test.
- **No secrets in the project.** The admin password is read at run time from
  `-Dadmin.password`, the `QUEUELESS_ADMIN_PASSWORD` environment variable, or
  the git-ignored `backend/application-local.properties`.

## Run

Needs Java 21, Chrome (or Edge), the backend on port 8090 and the front end on
port 5174. Selenium downloads the browser driver by itself on the first run.

Full regression:

```powershell
.\mvnw.cmd test
```

Smoke only:

```powershell
.\mvnw.cmd test "-Dsuite=testng-smoke.xml"
```

Watch it in a visible browser:

```powershell
.\mvnw.cmd test "-Dheadless=false"
```

Use Edge:

```powershell
.\mvnw.cmd test "-Dbrowser=edge"
```

Reports: `reports/extent-report.html` (screenshots in `reports/screenshots/`)
and TestNG's own in `target/surefire-reports/`. Both folders are git-ignored;
a copy of the last recorded regression run is in `docs/reports/ui/`.

The tests cancel all of today's active tokens before they start, and leave
test customers (`sel.*@test.local`) behind. Run `database/reset-test-data.sql`
afterwards to clean up. Do not run them against data you want to keep.

## Recorded runs – 2026-12-31

Chrome 159 headless, Windows 11.

| Suite | Runs | Passed | Failed | Skipped | Time |
|---|---|---|---|---|---|
| Regression (`testng.xml`) | 35 | 35 | 0 | 0 | 123 s |
| Smoke (`testng-smoke.xml`) | 7 | 7 | 0 | 0 | |

The failure path was checked once on purpose: one login test was run with a
wrong admin password. It failed with a timeout as expected, the build exited
with an error, and a screenshot was saved and linked in the report.

Only Chrome was run. The Edge option exists in the code but was not executed.
