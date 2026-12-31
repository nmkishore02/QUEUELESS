# QUEUELESS – API Reference

Base URL (local): `http://localhost:8090`. All bodies are JSON.

## Authentication

`POST /api/auth/login` returns a JWT. Send it on every other request:

```
Authorization: Bearer <token>
```

The token lasts 60 minutes. There are two roles: `CUSTOMER` and `ADMIN`.

## Errors

Every error has the same shape:

```json
{
  "timestamp": "2026-12-31T03:45:10.123Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/auth/register",
  "fieldErrors": { "email": "Email must be a valid email address" }
}
```

`fieldErrors` is present only for validation failures.

| Status | Meaning in this API |
|---|---|
| 400 | Invalid or missing input, malformed JSON, wrong type in the address |
| 401 | No token, or the token is invalid or expired; wrong email or password on login |
| 403 | Logged in, but the role or ownership does not allow it |
| 404 | The service or token does not exist; call-next on an empty queue |
| 405 | HTTP method not supported for this address |
| 409 | The request conflicts with current data: duplicate email, duplicate active token, illegal status change |
| 415 | Body is not `application/json` |

## Endpoints

| Method | Path | Who | Success | Purpose |
|---|---|---|---|---|
| GET | `/api/health` | anyone | 200 | Application and database status |
| POST | `/api/auth/register` | anyone | 201 | Create a customer account |
| POST | `/api/auth/login` | anyone | 200 | Log in, get a JWT |
| GET | `/api/auth/me` | logged in | 200 | The current user |
| GET | `/api/services` | logged in | 200 | Active services with queue size |
| POST | `/api/tokens` | customer | 201 | Take a token |
| GET | `/api/tokens/my` | customer | 200 | All my tokens, newest first |
| GET | `/api/tokens/{id}` | customer (owner) | 200 | One of my tokens |
| PATCH | `/api/tokens/{id}/cancel` | customer (owner) | 200 | Cancel my waiting token |
| GET | `/api/admin/tokens` | admin | 200 | Tokens of a day, with filters |
| POST | `/api/admin/services/{id}/call-next` | admin | 200 | Call the longest-waiting customer |
| PATCH | `/api/admin/tokens/{id}/status` | admin | 200 | Complete, no-show or cancel |
| GET | `/api/admin/tokens/{id}/history` | admin | 200 | Status changes of a token |
| GET | `/api/admin/stats` | admin | 200 | Day statistics |
| GET | `/api/admin/services` | admin | 200 | All services, including inactive |
| POST | `/api/admin/services` | admin | 201 | Create a service |
| PUT | `/api/admin/services/{id}` | admin | 200 | Update a service |

## Details

### POST /api/auth/register

```json
{ "fullName": "Meera Nair", "email": "meera@example.com", "phone": "9876543210", "password": "Passw0rd1" }
```

| Field | Rule |
|---|---|
| `fullName` | Required, 2 to 100 characters after trimming |
| `email` | Required, valid address with a dot in the domain, at most 150 characters, unique ignoring case |
| `phone` | Optional; if given, exactly 10 digits |
| `password` | Required, 8 to 72 characters, at most 72 bytes, at least one letter and one digit |

201:

```json
{ "id": 12, "fullName": "Meera Nair", "email": "meera@example.com", "phone": "9876543210", "role": "CUSTOMER" }
```

Errors: 400 validation, 409 `An account with this email already exists`.

### POST /api/auth/login

```json
{ "email": "meera@example.com", "password": "Passw0rd1" }
```

200:

```json
{ "token": "<jwt>", "tokenType": "Bearer", "expiresIn": 3600,
  "user": { "id": 12, "fullName": "Meera Nair", "email": "meera@example.com", "phone": "9876543210", "role": "CUSTOMER" } }
```

Errors: 400 empty fields, 401 `Invalid email or password` (the same message
for an unknown email and for a wrong password).

### GET /api/services

```json
[ { "id": 2, "name": "Cash Deposit", "code": "B", "description": "...",
    "avgServiceMinutes": 5, "waitingCount": 3, "estimatedWaitMinutes": 15 } ]
```

`estimatedWaitMinutes` = `waitingCount` × `avgServiceMinutes`: the wait for someone joining now.

### POST /api/tokens

```json
{ "serviceId": 2 }
```

201:

```json
{ "id": 318, "tokenNumber": "B-003", "serviceId": 2, "serviceName": "Cash Deposit",
  "status": "WAITING", "queueDate": "2026-12-31",
  "position": 3, "tokensAhead": 2, "estimatedWaitMinutes": 10,
  "createdAt": "2026-12-31T03:45:10.123Z", "calledAt": null, "completedAt": null, "cancelledAt": null }
```

| Status | `position` | `tokensAhead` | `estimatedWaitMinutes` |
|---|---|---|---|
| WAITING | waiting tokens with a lower number + 1 | position − 1 | tokensAhead × average minutes |
| CALLED | 0 | 0 | 0 |
| COMPLETED, CANCELLED, NO_SHOW | null | null | null |

Errors: 400 missing or non-integer `serviceId`, 404 `Service not found`,
409 `You already have an active token for this service`,
409 `This service is not available at the moment`.

### PATCH /api/tokens/{id}/cancel

No body. 200 with the token (`status: CANCELLED`).
Errors: 403 not your token, 404, 409 `Only a waiting token can be cancelled; this token is CALLED`.

### GET /api/admin/tokens

Query parameters, all optional:

| Parameter | Meaning |
|---|---|
| `serviceId` | Only this service |
| `status` | One of `WAITING`, `CALLED`, `COMPLETED`, `CANCELLED`, `NO_SHOW`; may be repeated |
| `date` | `yyyy-MM-dd`; default today |

```json
[ { "id": 318, "tokenNumber": "B-003", "sequenceNo": 3, "serviceId": 2, "serviceName": "Cash Deposit",
    "customerId": 12, "customerName": "Meera Nair", "customerEmail": "meera@example.com", "customerPhone": "9876543210",
    "status": "WAITING", "queueDate": "2026-12-31", "createdAt": "...", "calledAt": null, "completedAt": null, "cancelledAt": null } ]
```

### POST /api/admin/services/{id}/call-next

No body. Moves the waiting token with the lowest number to `CALLED` and returns it.
Errors: 404 `Service not found`, 404 `No customers are waiting for this service`.

### PATCH /api/admin/tokens/{id}/status

```json
{ "status": "COMPLETED", "note": "Served at counter 1" }
```

`status` is `COMPLETED`, `NO_SHOW` or `CANCELLED`; `note` is optional, at most 255 characters.

| From | Allowed to |
|---|---|
| WAITING | CANCELLED (and CALLED, only through call-next) |
| CALLED | COMPLETED, NO_SHOW, CANCELLED |
| COMPLETED, CANCELLED, NO_SHOW | nothing |

Errors: 400 unknown or missing status, 404, 409 `A WAITING token cannot be changed to COMPLETED`,
409 `A token cannot be called directly: use call-next for its service`.

### GET /api/admin/tokens/{id}/history

```json
[ { "fromStatus": null, "toStatus": "WAITING", "changedBy": "Meera Nair", "changedAt": "...", "note": null },
  { "fromStatus": "WAITING", "toStatus": "CALLED", "changedBy": "System Admin", "changedAt": "...", "note": null } ]
```

### GET /api/admin/stats

Optional `date=yyyy-MM-dd`.

```json
{ "date": "2026-12-31", "totalTokens": 8, "waiting": 2, "called": 1, "completed": 1, "cancelled": 3, "noShow": 1,
  "averageWaitMinutes": 1.1, "averageServiceMinutes": 1.7,
  "services": [ { "serviceId": 2, "serviceName": "Cash Deposit", "totalTokens": 3, "waiting": 0, "called": 0,
                  "completed": 1, "cancelled": 1, "noShow": 1 } ] }
```

Average wait is created → called; average service is called → completed. Both are `null` when there is no data.

### POST /api/admin/services, PUT /api/admin/services/{id}

```json
{ "name": "Locker Access", "code": "L", "description": "Safe deposit lockers", "avgServiceMinutes": 10, "active": true }
```

| Field | Rule |
|---|---|
| `name` | Required, 2 to 100 characters, unique |
| `code` | Required, 1 to 5 letters, unique; becomes the token prefix |
| `description` | Optional, at most 255 characters |
| `avgServiceMinutes` | Required, 1 to 240 |
| `active` | Optional; an inactive service is hidden from customers |

Errors: 400 validation, 404 on update, 409 duplicate name or code.
