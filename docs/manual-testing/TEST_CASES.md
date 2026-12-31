# QUEUELESS – Manual Test Cases

Results are from cycle 1, 2026-12-30. "Fail → Pass" means the case failed, a
defect was raised and fixed, and the case passed on retest. Defects are in
[BUG_REPORTS.md](BUG_REPORTS.md). Password used for test customers: `Passw0rd1`.

Priority: P1 = main flow, P2 = important rule, P3 = edge case.
Type: UI = done through the screen, API = sent straight to the REST API.

## 1. Registration

Precondition for all: not logged in; Register page open (`/register`), or for API cases `POST /api/auth/register`.

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| REG-01 | Register with valid details | UI | P1 | Name `Meera Nair`, email `meera.mt@test.local`, phone `9876543210`, password and confirm `Passw0rd1`; submit | Goes to Login; success message; email pre-filled | Login page, toast "Account created. Please log in.", email pre-filled | Pass |
| REG-02 | Submit empty form | UI | P2 | Leave everything empty; submit | Stays on page; required message on name, email, password, confirm | "Full name is required", "Email is required", "Password is required", "Please confirm your password" | Pass |
| REG-03 | Invalid email format | UI | P2 | Email `meera@` | Email error | "Enter a valid email address" | Pass |
| REG-04 | Password too short | UI | P2 | Password `Ab1` (3 characters) | Password error | "Password must be 8 to 72 characters" | Pass |
| REG-05 | Password without a digit | UI | P2 | Password `abcdefgh` | Password error | "Password must contain at least one letter and one digit" | Pass |
| REG-06 | Confirm password differs | UI | P2 | Password `Passw0rd1`, confirm `Passw0rd2` | Confirm error | "Passwords do not match" | Pass |
| REG-07 | Phone with 5 digits | UI | P3 | Phone `98765` | Phone error | "Phone must be exactly 10 digits" | Pass |
| REG-08 | One-letter name | UI | P3 | Name `M` | Name error | "Full name must be 2 to 100 characters" | Pass |
| REG-09 | Duplicate email in different case | UI | P1 | After REG-01, register again with `MEERA.MT@test.local` | Rejected: email already used | "An account with this email already exists" | Pass |
| REG-10 | Name containing a script tag | UI | P2 | Name `<script>alert(1)</script>`, email `script.mt@test.local` | Accepted as plain text (shown safely later, see SEC-02) | Account created | Pass |
| REG-11 | Name that is one character after trimming | API | P3 | `fullName` = `"A "` (letter + space) | 400, name error | 201, account created with name `A` | Fail → Pass (BUG-002) |
| REG-12 | Email with spaces around it | API | P3 | `email` = `"  probe2@test.local  "` | Spaces ignored, 201 | 400 "Email must be a valid email address" | Fail → Pass (BUG-003) |
| REG-13 | Phone sent as empty text | API | P3 | `phone` = `""` | Treated as not given, 201 | 400 "Phone must be exactly 10 digits" | Fail → Pass (BUG-004) |
| REG-14 | Email without a dot in the domain | API | P3 | `email` = `probe6@localhost` | 400, same rule as the form | 201, account created | Fail → Pass (BUG-005) |
| REG-15 | Password under 72 characters but over 72 bytes | API | P2 | Password `Aa1` followed by 40 × `é` (43 characters, 83 bytes) | 400 with a password error | 500 "An unexpected error occurred" | Fail → Pass (BUG-001) |
| REG-16 | Password of 83 characters | API | P3 | Password `Aa1` + 80 × `x` | 400 | 400 "Password must be 8 to 72 characters" | Pass |

## 2. Login and session

Precondition: customer `meera.mt@test.local` exists (REG-01).

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| LOG-01 | Valid customer login | UI | P1 | Email `meera.mt@test.local`, password `Passw0rd1`; submit | Customer dashboard | `/dashboard` shown with services | Pass |
| LOG-02 | Empty form | UI | P2 | Submit with nothing entered | Required messages | "Email is required", "Password is required" | Pass |
| LOG-03 | Invalid email format | UI | P3 | Email `meera` | Email error | "Enter a valid email address" | Pass |
| LOG-04 | Wrong password | UI | P1 | Correct email, password `WrongPass1` | Generic error, stays on page | "Invalid email or password" | Pass |
| LOG-05 | Unregistered email | UI | P1 | `nobody.mt@test.local` / `Passw0rd1` | Same message as LOG-04 (must not reveal which emails exist) | "Invalid email or password" | Pass |
| LOG-06 | Email typed in upper case | UI | P3 | `MEERA.MT@TEST.LOCAL` / `Passw0rd1` | Logs in | Dashboard, name "Meera Nair", role "Customer", toast "Welcome, Meera Nair" | Pass |
| LOG-07 | Log out | UI | P1 | Click Log out | Back to Login, message shown | `/login`, toast "You have been logged out" | Pass |
| LOG-08 | Open a protected page without logging in | UI | P1 | Open `/dashboard` directly | Sent to Login | `/login` | Pass |
| LOG-09 | Refresh keeps the session | UI | P2 | Logged in; reload `/dashboard` | Still logged in | Dashboard, "Meera Nair" | Pass |
| LOG-10 | Customer opens the admin page | UI | P1 | Logged in as customer; open `/admin` | Not shown; sent to own dashboard | `/dashboard`; admin screen not rendered | Pass |
| LOG-11 | Logged-in user opens Login | UI | P3 | Logged in; open `/login` | Sent to dashboard | `/dashboard` | Pass |

## 3. Token generation and duplicate prevention

Precondition: Ravi Kumar holds B-001 and Anil Verma holds B-002 (both WAITING, Cash Deposit). Meera is logged in.

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| TOK-01 | Generate a token | UI | P1 | Click Get token on Cash Deposit | Token B-003, Waiting, position 3, 2 ahead, wait 10 min (2 × 5) | B-003, Waiting, position 3, 2 ahead, "10 min", toast "Your token for Cash Deposit is B-003" | Pass |
| TOK-02 | Duplicate blocked on the screen | UI | P1 | Look at the Cash Deposit button after TOK-01 | Button disabled | "You have a token", disabled | Pass |
| TOK-03 | Duplicate blocked by the server | API | P1 | `POST /api/tokens {"serviceId":2}` with Meera's session | 409 | 409 "You already have an active token for this service" | Pass |
| TOK-04 | Token for a second service | UI | P2 | Click Get token on Account Opening | A-001, position 1, no wait; two active tickets | A-001, position 1, "No wait", 2 tickets | Pass |
| TOK-05 | Service card shows queue size | UI | P2 | Read the Cash Deposit card after TOK-01 | 3 waiting, 15 min for a new arrival | "3", "15 min" | Pass |
| TOK-06 | Decimal service id | API | P3 | `POST /api/tokens {"serviceId":2.5}` | 400, no token | 201, token B-004 created for service 2 | Fail → Pass (BUG-006) |

## 4. Queue position

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| POS-01 | Position moves up when someone ahead cancels | UI | P1 | Meera watches B-003 (position 3). Ravi cancels B-001. Do not reload | Within about 5 s: position 2, 1 ahead, 5 min | Position 2, 1 ahead, "5 min", no reload | Pass |
| POS-02 | Customer is told when called | UI | P1 | Admin calls next on Cash Deposit twice (B-002, then B-003). Do not reload | B-003 shows Called and a "your turn" message | Status CALLED, "It is your turn — please go to the counter now.", toast "Token B-003: it is your turn. Please go to the counter." | Pass |

## 5. Cancellation

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| CAN-01 | Dismiss the cancel dialog | UI | P2 | Click Cancel on A-001; choose "Keep it" | Dialog closes; token still active | Dialog text "You will lose your place in the Account Opening queue (token A-001)."; closed; token still active | Pass |
| CAN-02 | Confirm cancellation | UI | P1 | Click Cancel on A-001; confirm | Ticket removed; history shows A-001 Cancelled; Get token enabled again | Ticket gone, history "A-001 CANCELLED", toast "Token A-001 was cancelled", button enabled | Pass |
| CAN-03 | New token after cancelling | UI | P2 | Click Get token on Account Opening again | New number, not a reused one | A-002, position 1 | Pass |
| CAN-04 | No cancel button once called | UI | P2 | Look at B-003 after POS-02 | No Cancel button | Not shown | Pass |
| CAN-05 | Cancel a called token through the API | API | P2 | `PATCH /api/tokens/{id}/cancel` for B-003 | 409 | 409 "Only a waiting token can be cancelled; this token is CALLED" | Pass |

## 6. Admin operations

Precondition: tokens as left by sections 3–5, plus D-001 (script-tag user), D-002 and C-001 (Ravi) waiting. Admin logged in.

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| ADM-01 | Admin login | UI | P1 | Log in with the seeded admin | Admin dashboard | `/admin`, "System Admin", "Administrator" | Pass |
| ADM-02 | Active tokens and statistics | UI | P1 | Read the list and the statistic cards | 6 active tokens; Waiting 4, At counter 2, Cancelled 2, Total 8 | Exactly that | Pass |
| ADM-03 | Call next | UI | P1 | Click Call next on Account Opening | Lowest waiting token (A-002) becomes Called; counts update | Toast "Now calling A-002 – Meera Nair"; row CALLED; waiting 0, at counter 1 | Pass |
| ADM-04 | Call next on an empty queue | UI | P2 | Look at the Account Opening button after ADM-03 | Disabled | "No one waiting", disabled | Pass |
| ADM-05 | Complete a called token | UI | P1 | Click Complete on B-002 | Leaves the active list; Completed +1 | Row gone; toast "Token B-002 completed"; Completed 0 → 1 | Pass |
| ADM-06 | Mark no-show | UI | P1 | Click No show on B-003; confirm | Leaves the active list; No show = 1 | Row gone; toast "Token B-003 marked as no-show"; No show 1 | Pass |
| ADM-07 | Dismiss the no-show dialog | UI | P3 | Click No show on B-003; choose "Go back" | Nothing changes | Dialog "Token B-003 – Meera Nair (Cash Deposit). This cannot be undone."; closed; still CALLED | Pass |
| ADM-08 | Cancel a waiting token | UI | P2 | Click Cancel on D-001; confirm | Leaves the list; Cancelled +1 | Row gone; toast "Token D-001 cancelled"; Cancelled 3 | Pass |
| ADM-09 | Filters | UI | P2 | a) Show = All of today. b) Service = Cash Deposit. c) Show = Waiting | a) all 8 tokens. b) only B-001, B-002, B-003. c) empty-state message | a) 8 rows. b) B-001 CANCELLED, B-002 COMPLETED, B-003 NO_SHOW. c) "No tokens match this view." | Pass |
| ADM-10 | Statistics after the actions | UI | P2 | Read the cards | Waiting 2, At counter 1, Completed 1, Cancelled 3, No show 1, Total 8 | Exactly that (also equals the database, see DB-01) | Pass |
| ADM-11 | Admin opens the customer page | UI | P3 | Open `/dashboard` as admin | Sent back to `/admin` | `/admin` | Pass |
| ADM-12 | Customer calls the admin API | API | P1 | `GET /api/admin/tokens` with a customer session | 403 | 403 "You do not have permission to do this" | Pass |
| ADM-13 | Only legal actions are offered | UI | P2 | Read the buttons on each row | Waiting: Cancel only. Called: Complete, No show, Cancel | A-002 CALLED [Complete, No show, Cancel]; D-002, C-001 WAITING [Cancel] | Pass |

## 7. Security basics

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| SEC-01 | Tampered session token | UI | P1 | Put `abc.def.ghi` in browser storage as the session token; open `/dashboard` | Sent to Login; bad token removed | `/login`; token removed | Pass |
| SEC-02 | Script tag in a name is shown as text | UI | P1 | As admin, view the row for the REG-10 user | Name shown literally; no script runs | Text `<script>alert(1)</script>` shown; no script element in the table; no alert | Pass |
| SEC-03 | Passwords are stored hashed | DB | P1 | Count users whose `password_hash` is not a 60-character BCrypt value | 0 | 0 | Pass |

## 8. Invalid requests and resilience

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| NEG-01 | Server stops while a page is open | UI | P2 | Admin dashboard open; stop the backend | Warning shown; last data kept; user not logged out | "Cannot reach the server. Showing the last known information — retrying automatically."; data kept; still on `/admin` | Pass |
| NEG-02 | Server comes back | UI | P2 | Start the backend again; do not reload | Warning disappears by itself | Banner gone after the next refresh | Pass |
| NEG-03 | Wrong type in the address | API | P3 | `GET /api/tokens/99999999999999999999`; `GET /api/admin/stats?date=2026-13-45` | 400 with a message naming the bad value | 400, but message is only "Bad Request" | Fail → Pass (BUG-007) |
| NEG-04 | Wrong content type | API | P3 | `POST /api/auth/login` with `Content-Type: text/plain` | 415 | 415 "Unsupported Media Type" | Pass |
| NEG-05 | Oversized admin note | API | P3 | `PATCH /api/admin/tokens/{id}/status` with a 300-character note | 400 | 400 "Note must be at most 255 characters" | Pass |

## 9. Database verification

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| DB-01 | Stored statuses match the screens | DB | P1 | `SELECT status, COUNT(*) FROM tokens GROUP BY status` after section 6 | WAITING 2, CALLED 1, COMPLETED 1, CANCELLED 3, NO_SHOW 1 | Exactly that | Pass |
| DB-02 | Every status change is recorded | DB | P2 | Read `token_status_history` for B-003 | 3 rows: → WAITING by customer, WAITING → CALLED by admin, CALLED → NO_SHOW by admin | Exactly that | Pass |

## 10. Responsive layout

| ID | Title | Type | Pri | Steps / data | Expected | Actual | Result |
|---|---|---|---|---|---|---|---|
| RSP-01 | Admin dashboard at phone width | UI | P3 | Emulate 375 × 812 | Cards stack; no sideways scrolling | Cards in two columns; no horizontal overflow | Pass |
