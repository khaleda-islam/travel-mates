# Event Contracts: Travel Mates Iteration 1
_Version: 1.0 | Status: Draft | Scope: Internal application notifications only_

## Event-surface decision

Iteration 1 does not expose a Kafka topic, webhook, public event API, or externally consumable event stream. The Must-Have stories do not require an activity feed or asynchronous consumer. Database transactions and REST responses are the source of truth.

Implementations may use in-process notifications for logging or cache invalidation, but such notifications must not be required for correctness. No external consumer may depend on them until a future specification defines delivery, ordering, replay, and idempotency.

## Internal notification envelope

If an implementation uses an internal application event, it must use this logical envelope and must be emitted only after the corresponding database transaction commits:

```json
{
  "eventId": "uuid",
  "eventType": "trip.created",
  "occurredAt": "ISO-8601 timestamp",
  "actorId": "user-uuid",
  "tripId": "trip-uuid",
  "entityId": "entity-uuid",
  "schemaVersion": 1
}
```

`actorId`, `tripId`, and `entityId` are internal identifiers. Passwords, JWTs, invite tokens, verification tokens, signed URLs, media secrets, and unnecessary PII must never be included.

## Defined internal event types

These event types are optional implementation notifications, not public API commitments:

| Event type | Emitted after | Entity ID | Required consumer behavior |
|---|---|---|---|
| `user.registered` | User row and verification-token transaction commits | User ID | None in Iteration 1; mail delivery is a service operation |
| `user.verified` | Account status changes to verified | User ID | None |
| `trip.created` | Trip and organizer membership commit | Trip ID | None |
| `membership.joined` | New active membership commits | Membership ID | None |
| `expense.created` | Expense and all equal split rows commit | Expense ID | None; balance reads query source tables |
| `calendar.event.created` | Calendar event commits | Event ID | None |
| `media.confirmed` | MediaItem metadata commits after storage validation | Media ID | None; gallery reads query MediaItem |

## Event invariants

- Notifications are never emitted for rolled-back transactions.
- A notification may be delivered more than once internally; consumers must be idempotent if introduced later.
- Event ordering is not a business guarantee in Iteration 1.
- The REST response and committed database state remain authoritative when an internal notification fails.
- Adding an external consumer requires a new reviewed contract and a new implementation plan.

