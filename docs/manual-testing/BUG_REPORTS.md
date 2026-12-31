# QUEUELESS – Bug Reports

Only defects that were actually observed in cycle 1 (2026-12-30) are listed.
All were found by sending requests straight to the API, because the web form
blocks most of these values before they are sent. Each fix has an automated
regression test in
`backend/src/test/java/com/queueless/regression/BugFixRegressionTest.java`.

| ID | Summary | Severity | Priority | Status |
|---|---|---|---|---|
| BUG-001 | Server error (500) when the password is under 72 characters but over 72 bytes | High | P1 | Fixed, retested |
| BUG-002 | A name of one letter plus a space is accepted | Low | P3 | Fixed, retested |
| BUG-003 | Email with spaces around it is rejected instead of trimmed | Low | P3 | Fixed, retested |
| BUG-004 | Empty phone text is rejected although phone is optional | Low | P3 | Fixed, retested |
| BUG-005 | API accepts an email the web form rejects (`user@localhost`) | Low | P3 | Fixed, retested |
| BUG-006 | Decimal service id is silently cut to a whole number and a token is created | Medium | P2 | Fixed, retested |
| BUG-007 | Wrong type in the address returns 400 with no useful message | Low | P3 | Fixed, retested |

Environment for all: Windows 11, backend on `http://localhost:8090`, MySQL 8, commit `cc7f512`.

---

## BUG-001 – Server error when the password is under 72 characters but over 72 bytes

- **Test case:** REG-15 · **Severity:** High · **Priority:** P1
- **Steps**
  1. `POST /api/auth/register` with a valid name and email and the password
     `Aa1` followed by 40 × `é` (43 characters; 83 bytes in UTF-8).
- **Expected:** 400 with a message on the `password` field.
- **Actual:** 500 `{"message":"An unexpected error occurred"}`. Server log:
  `IllegalArgumentException: password cannot be more than 72 bytes`.
- **Cause:** the rule checked the number of *characters* (`@Size(max = 72)`),
  but BCrypt's limit is 72 *bytes*, and accented or non-English characters
  take more than one byte each.
- **Fix:** new validation rule `@MaxUtf8Bytes(72)` on the password.
- **Retest:** 400 "Password is too long: accented and non-English characters
  count as more than one". A password of exactly 72 bytes registers and logs in.

## BUG-002 – A name of one letter plus a space is accepted

- **Test case:** REG-11 · **Severity:** Low · **Priority:** P3
- **Steps:** `POST /api/auth/register` with `"fullName": "A "`.
- **Expected:** 400 "Full name must be 2 to 100 characters".
- **Actual:** 201; the account is stored with the name `A`.
- **Cause:** the length rule ran before the value was trimmed.
- **Fix:** request values are trimmed before validation.
- **Retest:** 400 with the expected message.

## BUG-003 – Email with spaces around it is rejected

- **Test case:** REG-12 · **Severity:** Low · **Priority:** P3
- **Steps:** `POST /api/auth/register` with `"email": "  probe2@test.local  "`.
- **Expected:** the spaces are ignored and the account is created.
- **Actual:** 400 "Email must be a valid email address".
- **Cause / fix:** same as BUG-002 (trim before validation); login trims too.
- **Retest:** 201 and the stored email has no spaces.

## BUG-004 – Empty phone text is rejected although phone is optional

- **Test case:** REG-13 · **Severity:** Low · **Priority:** P3
- **Steps:** `POST /api/auth/register` with `"phone": ""`.
- **Expected:** treated the same as leaving phone out; 201.
- **Actual:** 400 "Phone must be exactly 10 digits".
- **Fix:** blank phone is converted to "not given".
- **Retest:** 201 with `"phone": null`.

## BUG-005 – API accepts an email the web form rejects

- **Test case:** REG-14 · **Severity:** Low · **Priority:** P3
- **Steps:** `POST /api/auth/register` with `"email": "probe6@localhost"`.
- **Expected:** 400, the same rule as the form (the domain needs a dot).
- **Actual:** 201; account created.
- **Cause:** front end and back end used different email rules.
- **Fix:** the back end now also requires a dot in the domain.
- **Retest:** 400 "Email must be a valid email address".

## BUG-006 – Decimal service id creates a token

- **Test case:** TOK-06 · **Severity:** Medium · **Priority:** P2
- **Steps:** as a customer, `POST /api/tokens` with `{"serviceId": 2.5}`.
- **Expected:** 400 and no token.
- **Actual:** 201; token B-004 created for service 2 (2.5 was cut to 2).
- **Cause:** the JSON reader converts decimals to whole numbers by default.
- **Fix:** `spring.jackson.deserialization.accept-float-as-int=false`.
- **Retest:** 400; the token count is unchanged.
- **Note:** the 400 message is the general "Request body is missing or is not
  valid JSON". It does not name the field. Left as is; recorded as a known limitation.

## BUG-007 – Wrong type in the address returns an unhelpful message

- **Test case:** NEG-03 · **Severity:** Low · **Priority:** P3
- **Steps:** `GET /api/tokens/99999999999999999999` or `GET /api/admin/stats?date=2026-13-45`.
- **Expected:** 400 with a message saying which value is wrong.
- **Actual:** 400 with `"message": "Bad Request"`.
- **Fix:** the error handler now names the parameter.
- **Retest:** 400 "Invalid value for 'id'" and "Invalid value for 'date'".
