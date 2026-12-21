# Public Interfaces: Travel Mates Iteration 1
_Version: 1.0 | Status: Draft | Implements: US-001–US-005, US-007, US-008, US-010, US-013, US-016, US-017_

All endpoints use JSON unless stated otherwise. Protected endpoints require `Authorization: Bearer <JWT>`. The API is versioned under `/api/v1`. Every error uses the standard envelope below.

## Standard error envelope

```json
{
  "timestamp": "2026-10-15T00:00:00Z",
  "status": 403,
  "error": "Forbidden",
  "message": "User is not an active member of this trip workspace",
  "path": "/api/v1/trips/123/expenses"
}
```

## Web API interfaces

### Authentication

#### `POST /api/v1/auth/register`

Creates an unverified user and requests a verification message.

Request:

```json
{
  "email": "member@example.com",
  "password": "password meeting configured policy",
  "displayName": "Alex"
}
```

Responses:

| Status | Meaning |
|---:|---|
| 201 | Account created; no access token is issued before verification |
| 400 | Invalid email, password, or required field |
| 409 | Email already registered |
| 503 | Verification-mail provider unavailable |

#### `GET /api/v1/auth/verify?token={verificationToken}`

Consumes a valid verification token and marks the account verified.

| Status | Meaning |
|---:|---|
| 200 | Account verified |
| 400 | Missing, malformed, expired, or already-used token |

#### `POST /api/v1/auth/login`

Request:

```json
{
  "email": "member@example.com",
  "password": "user password",
  "inviteToken": "optional pending invite token"
}
```

Response `200`:

```json
{
  "accessToken": "JWT",
  "expiresInSeconds": 86400,
  "user": {
    "id": "user-uuid",
    "email": "member@example.com",
    "displayName": "Alex",
    "verified": true
  },
  "pendingInviteToken": "optional preserved token"
}
```

`401` is returned for invalid credentials; `403` is returned for an unverified account. The client must send the returned token as `Authorization: Bearer <JWT>` and must re-authenticate after 24 hours.

### Trips and membership

#### `POST /api/v1/trips`

Creates a trip. Organizer-only operations use the organizer identity derived from the JWT, not a client-supplied role.

Request:

```json
{
  "name": "Family Weekend",
  "destination": "Optional destination",
  "startDate": "2026-08-01",
  "endDate": "2026-08-04"
}
```

`name` is required. Dates and destination are optional. Response `201` returns `Trip`.

#### `GET /api/v1/trips`

Returns trips for which the authenticated user has active membership. Response `200` returns a paginated `TripSummary[]`.

#### `GET /api/v1/trips/{tripId}`

Returns the trip and membership-safe summary. Active membership is required.

#### `PATCH /api/v1/trips/{tripId}`

Organizer-only update of `name`, `destination`, and optional date boundaries. Response `200` returns `Trip`.

#### `DELETE /api/v1/trips/{tripId}/members/{userId}`

Organizer-only removal. The removed member loses access immediately. Response `204`.

### Invite links

#### `POST /api/v1/trips/{tripId}/invites`

Organizer-only. Creates or replaces the active reusable invite token with expiry exactly seven days after generation.

Response `201`:

```json
{
  "inviteUrl": "https://app.example/join?token=opaque-token",
  "expiresAt": "2026-10-22T00:00:00Z"
}
```

#### `POST /api/v1/trips/{tripId}/invites/email`

Organizer-only. Sends invitation messages to one or more email addresses using the active invite URL.

Request:

```json
{
  "emails": ["member@example.com"]
}
```

Response `202` acknowledges the asynchronous mail request. Delivery exhaustion marks the invitation `FAILED_TO_SEND`; it does not roll back the trip transaction. The response must not include credentials or expose tokens in logs.

#### `DELETE /api/v1/trips/{tripId}/invites/active`

Organizer-only immediate revocation. Response `204`.

#### `GET /api/v1/invites/{inviteToken}`

Returns safe join-screen information for a valid token without exposing private trip data.

#### `POST /api/v1/invites/{inviteToken}/join`

Requires an authenticated user. Creates an active membership if one does not already exist; repeated requests are idempotent.

Response `201` for a new membership and `200` for an existing membership:

```json
{
  "tripId": "trip-uuid",
  "userId": "user-uuid",
  "role": "MEMBER",
  "status": "ACTIVE"
}
```

### Expenses and balances

#### `POST /api/v1/trips/{tripId}/expenses`

All active members may create equal-split expenses.

Request:

```json
{
  "description": "Shared dinner",
  "amountCents": 18000,
  "expenseDate": "2026-08-02",
  "payerMemberId": "member-uuid",
  "idempotencyKey": "client-generated-uuid"
}
```

The request does not accept custom split amounts or participant exclusions in Iteration 1. Response `201` returns:

```json
{
  "id": "expense-uuid",
  "tripId": "trip-uuid",
  "description": "Shared dinner",
  "amountCents": 18000,
  "expenseDate": "2026-08-02",
  "payerMemberId": "member-uuid",
  "splits": [
    {"memberId": "member-1", "shareCents": 6000}
  ],
  "createdAt": "2026-08-02T19:00:00Z"
}
```

#### `GET /api/v1/trips/{tripId}/expenses`

Returns the active member's authorized trip ledger in chronological order. Response `200` returns paginated `Expense[]`.

#### `GET /api/v1/trips/{tripId}/balances`

Response `200`:

```json
{
  "tripId": "trip-uuid",
  "balances": [
    {
      "memberId": "member-uuid",
      "displayName": "Alex",
      "netBalanceCents": -6000,
      "status": "OWES"
    }
  ],
  "totalNetBalanceCents": 0
}
```

`totalNetBalanceCents` must always be zero for a successful response.

### Calendar

#### `POST /api/v1/trips/{tripId}/events`

All active members may create events.

Request:

```json
{
  "title": "Dinner",
  "startAt": "2026-08-02T19:00:00-04:00",
  "endAt": "2026-08-02T21:00:00-04:00",
  "location": "Optional location",
  "notes": "Optional notes"
}
```

Response `201` returns `CalendarEvent`.

#### `GET /api/v1/trips/{tripId}/events`

Returns active-trip events ordered by start time. Response `200` returns paginated `CalendarEvent[]`.

### Media

#### `POST /api/v1/trips/{tripId}/media/sign`

All active members may request an upload ticket.

Request:

```json
{
  "mimeType": "image/jpeg",
  "fileSizeBytes": 5242880,
  "fileName": "beach.jpg"
}
```

Response `201`:

```json
{
  "uploadTicket": "ticket-uuid",
  "uploadUrl": "https://provider.example/signed-upload",
  "storageKey": "trip-uuid/object-key",
  "expiresAt": "2026-10-15T00:10:00Z",
  "maxFileSizeBytes": 10485760
}
```

The backend enforces `image/jpeg` and `image/png` up to 10 MB, `video/mp4` up to 25 MB, and a 1 GB aggregate trip quota.

#### `POST /api/v1/trips/{tripId}/media/confirm`

The browser calls this after direct upload succeeds.

Request:

```json
{
  "uploadTicket": "ticket-uuid",
  "storageKey": "trip-uuid/object-key",
  "mediaUrl": "https://provider.example/secure-object",
  "mimeType": "image/jpeg",
  "fileSizeBytes": 5242880
}
```

Response `201`:

```json
{
  "id": "media-uuid",
  "tripId": "trip-uuid",
  "uploaderId": "user-uuid",
  "mediaUrl": "https://provider.example/secure-object",
  "mimeType": "image/jpeg",
  "createdAt": "2026-10-15T00:05:00Z"
}
```

The backend must validate ticket ownership/expiry/use, storage metadata, MIME type, size, and aggregate quota before inserting `MediaItem`.

#### `GET /api/v1/trips/{tripId}/media`

Returns confirmed media in reverse chronological order. Response `200` returns a paginated `MediaItem[]`.

#### `GET /api/v1/trips/{tripId}/media/{mediaId}/download`

Returns an authorized redirect or secure download response for an active member. Response `404` is used for missing media; `403` is used for an unauthorized member.

## Code interfaces

The following interfaces are logical service/repository contracts. Concrete Spring services and repositories may use Java records and Spring Data implementations, but must preserve these responsibilities.

```java
public interface MembershipAuthorization {
    AuthorizedMember requireActiveMember(UUID userId, UUID tripId);
    void requireOrganizer(UUID userId, UUID tripId);
}

public interface ExpenseService {
    Expense createEqualSplit(UUID tripId, UUID actorId, CreateExpenseCommand command);
    Page<Expense> list(UUID tripId, UUID actorId, PageRequest page);
    BalanceSummary calculateBalances(UUID tripId, UUID actorId);
}

public interface CalendarService {
    CalendarEvent create(UUID tripId, UUID actorId, CreateCalendarEventCommand command);
    Page<CalendarEvent> list(UUID tripId, UUID actorId, PageRequest page);
}

public interface MediaService {
    UploadTicket sign(UUID tripId, UUID actorId, SignMediaCommand command);
    MediaItem confirm(UUID tripId, UUID actorId, ConfirmMediaCommand command);
    Page<MediaItem> list(UUID tripId, UUID actorId, PageRequest page);
    DownloadGrant authorizeDownload(UUID tripId, UUID actorId, UUID mediaId);
}
```

Repository interfaces must be the only persistence boundary for services:

```java
public interface TripRepository extends JpaRepository<TripEntity, UUID> {}
public interface MembershipRepository extends JpaRepository<MembershipEntity, UUID> {
    Optional<MembershipEntity> findActiveByTripIdAndUserId(UUID tripId, UUID userId);
}
public interface ExpenseRepository extends JpaRepository<ExpenseEntity, UUID> {
    List<ExpenseEntity> findAllByTripIdOrderByExpenseDateAscCreatedAtAsc(UUID tripId);
}
public interface CalendarEventRepository extends JpaRepository<CalendarEventEntity, UUID> {}
public interface MediaItemRepository extends JpaRepository<MediaItemEntity, UUID> {
    Page<MediaItemEntity> findByTripIdOrderByCreatedAtDesc(UUID tripId, Pageable pageable);
}
```

## External integration contracts

| Integration | Required behavior | Rate/timeout/retry policy |
|---|---|---|
| Resend/SMTP | Asynchronously send verification and invitation messages; never send passwords; record failed invitation delivery | 5-second connection/read timeout; at most 3 retries; exponential backoff, 1-second initial interval, 2.0 multiplier, jitter; invitation exhaustion marks `FAILED_TO_SEND` |
| Cloudinary/S3 | Issue short-lived upload instructions and validate confirmed object metadata | 3-second connection timeout; 5-second read timeout; at most 2 retries; exponential backoff, 500 ms initial interval, 2.0 multiplier, 2-second maximum, full jitter; no binary proxying through backend |
| Railway MySQL | Store transactional domain metadata with foreign keys and indexes | Connection pool/read/write timeout values require environment validation; no cross-service direct DB access |
| Vercel/Railway hosting | Serve frontend/backend over TLS and expose health/readiness | Deployment configuration is Wave 7 and must meet NFR availability/backup gates |

## Versioning and compatibility

- `/api/v1` is the Iteration 1 contract.
- Additive response fields are backward-compatible only when clients can ignore them.
- Renaming/removing fields or changing status semantics requires a contract version decision and updated acceptance tests.
- No frontend direct access to MySQL or cloud-provider secrets is permitted.
