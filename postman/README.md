# QUEUELESS – API tests (Postman / Newman)

| File | Purpose |
|---|---|
| `QUEUELESS.postman_collection.json` | 68 requests with 244 checks, in 5 folders |
| `QUEUELESS.local.postman_environment.json` | `baseUrl`, `adminEmail`, `adminPassword` (placeholder `CHANGE_ME`) |
| `run-newman.ps1` | Resets the database, runs the collection from the command line, writes the reports |
| `package.json` | Pins Newman and the HTML reporter |

## What is covered

| Folder | Requests | Examples |
|---|---|---|
| 0 Health | 1 | Application and database are up |
| 1 Authentication | 18 | Register (valid, duplicate, invalid fields, malformed JSON), login (wrong password, unknown email), current user with no / tampered / valid token |
| 2 Services | 2 | List needs a login; wait time = waiting × average minutes |
| 3 Tokens (customer) | 15 | Generate, duplicate (409), unknown service (404), position and wait, another customer's token (403) |
| 4 Admin queue | 32 | Role checks, call next, illegal status moves (409), complete, no-show, cancel, history, statistics |

Positive and negative cases are mixed in the order a real session would hit
them. Status codes checked: 200, 201, 400, 401, 403, 404, 405, 409.

## Ideas used (worth knowing for an interview)

- **Variables and chaining.** Login saves the JWT with
  `pm.collectionVariables.set("c1Token", ...)`; later requests send
  `Authorization: Bearer {{c1Token}}`. Token ids are passed on the same way.
- **Pre-request scripts.** The first request builds unique emails from the
  clock, so a second run does not fail with "email already exists".
- **Collection-level test.** One script at the top checks every response is JSON.
- **Database verification through the API.** After a change, a follow-up
  `GET` proves what was stored: for example after a refused cancel the token
  is still `WAITING`, and after call-next the second customer's position has
  dropped by one. Requests named "Verify stored: ..." do this.
- **Relative checks.** Statistics are compared with a "before" reading instead
  of fixed numbers.
- **Secrets stay out.** The admin password is passed on the command line from
  the git-ignored properties file, and the report hides request and response bodies.

## Run in Postman

1. Import the collection and the environment.
2. In the environment set `adminPassword` to the value of `ADMIN_PASSWORD` in
   `backend/application-local.properties`. Do not export it afterwards.
3. Reset the data: run `database/reset-test-data.sql` (the call-next checks
   expect nobody else in the Cash Deposit queue).
4. Run the whole collection in order with the Collection Runner.

## Run from the command line

The backend must be running on port 8090.

```powershell
npm install
```

```powershell
.\run-newman.ps1
```

Reports are written to `postman/reports/` (git-ignored). A copy of the last
recorded run is kept in `docs/reports/api/`.

## Recorded run – 2026-12-31

| | Executed | Failed |
|---|---|---|
| Requests | 68 | 0 |
| Assertions | 244 | 0 |
| Duration | 6.1 s | |
| Average response time | 16 ms | |

The first run of the day showed 3 failed assertions. All three were mistakes
in the test scripts, not in the application:

- "Wrong HTTP method" was sent without a token, so security answered 401
  before the method was checked. The request now carries a token and gets 405.
- "Statistics after" compared against a "before" reading that already
  included two of the three tokens.

Database checked directly in MySQL after the run:

| Check | Result |
|---|---|
| Customers stored | 2 (none of the 6 rejected registrations was saved) |
| Tokens | B-001 COMPLETED, B-002 CANCELLED, B-003 NO_SHOW |
| History rows | 3, 2 and 3: one per status change |
| Token counter for the service today | 3 (the rejected duplicate and decimal-id requests used no number) |
