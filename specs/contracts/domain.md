# Domain Model: Travel Mates Iteration 1
_Version: 1.0 | Status: Draft | Implements: US-001–US-005, US-007, US-008, US-010, US-013, US-016, US-017_

## Aggregate boundaries

`Trip` is the tenant boundary. Every trip-scoped entity carries a trip reference and is accessible only after active-membership authorization. `User` is a system identity; `Membership` connects a user to a trip and carries the organizer/member role. Expense, split, calendar, and media records belong to a trip and cannot be addressed across trip boundaries.

## Entities

### User

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `email` | string | Normalized, unique, required |
| `displayName` | string | Required; bounded length |
| `passwordHash` | string | BCrypt; plaintext never stored |
| `status` | enum | `UNVERIFIED`, `VERIFIED` |
| `createdAt` | timestamp | Required |

### Trip

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `name` | string | Required, bounded |
| `destination` | string nullable | Optional |
| `startDate` / `endDate` | date nullable | Both absent or valid ordered range |
| `createdBy` | UUID | References organizer user |
| `createdAt` | timestamp | Required |

### Membership

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `tripId` | UUID | Foreign key |
| `userId` | UUID | Foreign key |
| `role` | enum | `ORGANIZER`, `MEMBER`; the organizer cannot remove their own membership in Iteration 1 |
| `status` | enum | `ACTIVE`, `REMOVED` |
| `joinedAt` | timestamp | Required |

Unique constraint: `(tripId, userId)`; an active join is idempotent.

### InviteToken

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Internal identifier |
| `tripId` | UUID | Foreign key |
| `tokenHash` | string | Store hashed opaque token where possible |
| `expiresAt` | timestamp | Exactly seven days after generation |
| `revokedAt` | timestamp nullable | Revocation is immediate |
| `createdAt` | timestamp | Required |

Only one active invite token exists per trip after regeneration.

### Expense

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `tripId` | UUID | Foreign key |
| `description` | string | Required, bounded |
| `amountCents` | BIGINT | Positive |
| `expenseDate` | date | Required |
| `payerMemberId` | UUID | Active membership in same trip |
| `createdBy` | UUID | Active member |
| `createdAt` | timestamp | Required |
| `idempotencyKey` | UUID/string | Unique per actor/trip mutation window |

### ExpenseSplit

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `expenseId` | UUID | Foreign key |
| `memberId` | UUID | Active member in same trip at creation |
| `shareCents` | BIGINT | Non-negative |

Invariant: `sum(shareCents) == Expense.amountCents`. Iteration 1 creates one split for every active member.

### CalendarEvent

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `tripId` | UUID | Foreign key |
| `title` | string | Required, bounded |
| `startAt` / `endAt` | timestamp | Required; start before end |
| `location` | string nullable | Optional, bounded |
| `notes` | string nullable | Optional, bounded |
| `createdBy` | UUID | Active member |
| `createdAt` | timestamp | Required |

### MediaItem

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Primary key |
| `tripId` | UUID | Foreign key |
| `uploaderId` | UUID | Active member at confirmation |
| `storageKey` | string | Provider object key |
| `mediaUrl` | string | Secure provider URL/reference |
| `mimeType` | enum | `image/jpeg`, `image/png`, `video/mp4` |
| `fileSizeBytes` | BIGINT | Image <= 10 MB; video <= 25 MB |
| `createdAt` | timestamp | Required |

Trip invariant: sum of confirmed `fileSizeBytes` <= 1 GB.

## Value objects

- `MoneyCents`: signed/unsigned BIGINT according to use; expense amounts and shares are positive/non-negative, balances may be signed.
- `TripMembershipKey`: `(tripId, userId)`.
- `InviteTokenReference`: opaque client token mapped to a stored hash and expiry/revocation state.
- `UploadTicketReference`: one-time ticket mapped to trip, user, object key, expiry, and used state.

## Aggregate invariants

1. No trip-scoped read/write occurs without active membership authorization.
2. Only an organizer can manage invite tokens, remove members, or update trip metadata.
3. Every expense has at least one split and split totals equal the expense amount.
4. Every balance calculation uses integer cents and total net is zero.
5. No confirmed media item exceeds type-specific size limits or the trip quota.
6. A media item is created only after a valid upload ticket and storage metadata confirmation.
7. Event times are valid and honor trip boundaries when present.
8. Verification, invite, and upload tokens are not reusable after their respective invalidation conditions.

## Relational schema outline

```sql
users(
  id uuid primary key,
  email varchar unique not null,
  display_name varchar not null,
  password_hash varchar not null,
  status varchar not null,
  created_at timestamp not null
);

trips(
  id uuid primary key,
  name varchar not null,
  destination varchar null,
  start_date date null,
  end_date date null,
  created_by uuid not null references users(id),
  created_at timestamp not null
);

memberships(
  id uuid primary key,
  trip_id uuid not null references trips(id),
  user_id uuid not null references users(id),
  role varchar not null,
  status varchar not null,
  joined_at timestamp not null,
  unique(trip_id, user_id)
);

expenses(
  id uuid primary key,
  trip_id uuid not null references trips(id),
  description varchar not null,
  amount_cents bigint not null,
  expense_date date not null,
  payer_member_id uuid not null references memberships(id),
  created_by uuid not null references users(id),
  idempotency_key varchar not null,
  created_at timestamp not null
);
```

The implementation may add normalized tables for verification tokens, invite tokens, expense splits, calendar events, upload tickets, and media items. Foreign keys and trip-scoped indexes are required.

## Evolution rules

- Additive nullable fields may be introduced without changing `/api/v1` semantics.
- Breaking changes require a new API version and updated contract tests.
- Custom split, settlement, and external events require a reviewed Iteration 2/domain evolution specification.
