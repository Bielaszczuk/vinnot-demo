# Events and tickets

Wine events published by organizers: discovering them by distance or with filters,
registering, confirming attendance, cancelling the registration and viewing
tickets. It also covers the nearby events notice area and the jobs that complete
ended events, expire holds and notify attendees. Registration payments are in
[Payments](../payments/README.md) and event management by the organizer is in
[Partners](../partner/README.md).

- Module code: `EVT`.
- Backend: package [`event`](../../../../backend/src/main/java/com/vinnot/event/).
- [Use cases](use-cases/README.md) · [Requirements](requirements.md) ·
  [Architecture](architecture.md) · [Testing](testing.md)

## Actors

| Actor | What they do in this module |
|---|---|
| Signed-in user | Discovers events, registers, confirms or cancels their registration, views their tickets and chooses their notice area |
| Organizer | Receives and reviews registrations (from [Partners](../partner/README.md)) and gets notices |
| System (scheduled jobs) | Completes ended events, expires holds and sends reminders |
| Email and push service | Delivers registration, change, cancellation, reminder and nearby event notices |

## Business rules

| Rule | Detail | Where |
|---|---|---|
| Access | Every event read requires a session | [`EventController.java`](../../../../backend/src/main/java/com/vinnot/event/infrastructure/web/controller/EventController.java) |
| Lists | Only `PUBLISHED` or `SOLD_OUT` events whose end is after the request | [`EventPersistenceAdapter.java`](../../../../backend/src/main/java/com/vinnot/event/infrastructure/persistence/adapter/EventPersistenceAdapter.java) |
| Distance | Radius from 0 to 500 km (0 means 100); the other events are returned only when none is nearby | [`DiscoverEventsQueryHandler.java`](../../../../backend/src/main/java/com/vinnot/event/application/query/handler/DiscoverEventsQueryHandler.java) |
| Details | An event is visible if it was published at least once and is not a draft; the organizer and staff also see private ones | [`GetEventByIdQueryHandler.java`](../../../../backend/src/main/java/com/vinnot/event/application/query/handler/GetEventByIdQueryHandler.java) |
| One active registration | Per person and event; 1 to 20 tickets within the event's maximum (6 by default) | [`RegisterForEventCommandHandler.java`](../../../../backend/src/main/java/com/vinnot/event/application/command/handler/RegisterForEventCommandHandler.java) |
| Closing | Registration closes at the deadline and never after the start | [`EventRegistrationSettings.java`](../../../../backend/src/main/java/com/vinnot/event/domain/valueobject/EventRegistrationSettings.java) |
| Capacity | Confirmed registrations and holds never exceed the capacity; when full the event becomes `SOLD_OUT` and goes back to `PUBLISHED` if places are freed | [`Event.java`](../../../../backend/src/main/java/com/vinnot/event/domain/model/Event.java) |
| Holds | Last what the event defines (1440 minutes by default); expired holds release the place | [`MaintainEventLifecycleCommandHandler.java`](../../../../backend/src/main/java/com/vinnot/event/application/command/handler/MaintainEventLifecycleCommandHandler.java) |
| Waitlist | Does not move up on its own when a place is freed | [`EventRegistration.java`](../../../../backend/src/main/java/com/vinnot/event/domain/model/EventRegistration.java) |
| Own cancellation | A confirmed registration paid online is cancelled by the organizer | [`CancelEventRegistrationCommandHandler.java`](../../../../backend/src/main/java/com/vinnot/event/application/command/handler/CancelEventRegistrationCommandHandler.java) |
| Reminders | Email and push between 24 and 1 hour before, and another push between 2 hours and 15 minutes before | [`SendEventRemindersService.java`](../../../../backend/src/main/java/com/vinnot/event/application/service/SendEventRemindersService.java) |
| Nearby events | Push on first publication, at most once a day, to people whose area matches | [`AnnounceNewEventNearbyService.java`](../../../../backend/src/main/java/com/vinnot/event/application/service/AnnounceNewEventNearbyService.java) |
| Notice area | A region or a point rounded to 0.1° with a 50 km radius | [`EventArea.java`](../../../../backend/src/main/java/com/vinnot/event/domain/valueobject/EventArea.java) |

## Event states

```mermaid
stateDiagram-v2
    [*] --> DRAFT: created
    DRAFT --> PUBLISHED: published
    PUBLISHED --> SOLD_OUT: capacity filled
    SOLD_OUT --> PUBLISHED: places freed
    PUBLISHED --> DRAFT: unpublished
    SOLD_OUT --> DRAFT: unpublished
    POSTPONED --> DRAFT: unpublished
    DRAFT --> POSTPONED: postponed
    PUBLISHED --> POSTPONED: postponed
    SOLD_OUT --> POSTPONED: postponed
    POSTPONED --> PUBLISHED: published again
    PUBLISHED --> COMPLETED: ends
    SOLD_OUT --> COMPLETED: ends
    COMPLETED --> [*]
    DRAFT --> CANCELLED: cancelled
    PUBLISHED --> CANCELLED: cancelled
    SOLD_OUT --> CANCELLED: cancelled
    POSTPONED --> CANCELLED: cancelled
    CANCELLED --> [*]
```

[View the full “Event states” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-events-readme-2a1f196ae1cf.svg)

The system sets `SOLD_OUT` from the capacity; it cannot be requested by hand. The lifecycle job completes published or sold-out events once they end; an editor can also request `COMPLETED` from any state except `CANCELLED`. `COMPLETED` and `CANCELLED` are final: no status change leaves them.

## Registration states

```mermaid
stateDiagram-v2
    state approved <<choice>>
    [*] --> REQUESTED: manual approval
    [*] --> WAITLISTED: no places
    [*] --> approved: automatic approval
    REQUESTED --> approved: the organizer approves
    WAITLISTED --> approved: the organizer approves
    REQUESTED --> WAITLISTED: no places
    approved --> AWAITING_PAYMENT: paid event
    approved --> AWAITING_ATTENDEE_CONFIRMATION: free with confirmation
    approved --> CONFIRMED: free automatic
    AWAITING_PAYMENT --> CONFIRMED: verified payment
    AWAITING_ATTENDEE_CONFIRMATION --> CONFIRMED: attendance confirmed
    AWAITING_PAYMENT --> EXPIRED: hold expires
    AWAITING_ATTENDEE_CONFIRMATION --> EXPIRED: hold expires
    EXPIRED --> CONFIRMED: payment approved before the expiry, places still free
    REQUESTED --> REJECTED: the organizer rejects
    WAITLISTED --> REJECTED: the organizer rejects
    AWAITING_PAYMENT --> REJECTED: the organizer rejects
    AWAITING_ATTENDEE_CONFIRMATION --> REJECTED: the organizer rejects
    REQUESTED --> CANCELLED: cancellation
    WAITLISTED --> CANCELLED: cancellation
    AWAITING_PAYMENT --> CANCELLED: cancellation
    AWAITING_ATTENDEE_CONFIRMATION --> CANCELLED: cancellation
    CONFIRMED --> CANCELLED: cancellation, refund or chargeback
    EXPIRED --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

[View the full “Registration states” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-events-readme-0ad002e7a1b1.svg)

A rejected or still pending online payment changes nothing: the registration stays `AWAITING_PAYMENT` and the buyer can pay again while the hold lasts ([Payments](../payments/README.md)).

## Where it lives

| Part | Location |
|---|---|
| API | [`EventController`](../../../../backend/src/main/java/com/vinnot/event/infrastructure/web/controller/EventController.java) under `/events`, [`MyTicketsController`](../../../../backend/src/main/java/com/vinnot/event/infrastructure/web/controller/MyTicketsController.java) under `/me/tickets` and [`EventAreaController`](../../../../backend/src/main/java/com/vinnot/event/infrastructure/web/controller/EventAreaController.java) under `/users/me/event-area` |
| Web | Pages `/events`, `/events/:id` and `/my-tickets` in [`pages/events`](../../../../frontend-react/src/presentation/pages/events/) |
| App | Events tab in `frontend-mobile/app/(app)/(tabs)/events/`, tickets in `frontend-mobile/app/(app)/my-tickets/` and logic in [`features/event`](../../../../frontend-mobile/src/presentation/features/event/) |

## Data

`V1` creates `events` and `event_registrations`; `V8` adds the registration
workflow and capacity, `V22` the publication history, `V35` the notice language,
`V40` the time zone, `V44` the schedule version, `V45` and `V48` the reminders
and `V50` the notice areas.

```mermaid
erDiagram
    users ||--o{ events : organizes
    events ||--o{ event_registrations : receives
    users ||--o{ event_registrations : "registers for"
    users ||--o| user_event_areas : chooses
    regions ||--o{ user_event_areas : "area by region"
    events {
        uuid id PK
        varchar title
        text description
        varchar event_type
        timestamptz start_date
        timestamptz end_date
        varchar timezone
        varchar location_name
        varchar location_city
        varchar location_region
        varchar location_country
        numeric latitude
        numeric longitude
        numeric price
        varchar currency
        integer max_attendees
        integer current_attendees
        integer held_attendees
        varchar status
        boolean published_once
        timestamptz registration_deadline
        integer max_tickets_per_registration
        varchar approval_mode
        boolean attendee_confirmation_required
        integer registration_hold_minutes
        bigint schedule_version
        uuid organizer_id FK
    }
    event_registrations {
        uuid id PK
        uuid event_id FK
        uuid user_id FK
        integer attendee_count
        varchar contact_name
        varchar contact_email
        varchar contact_phone
        varchar status
        varchar payment_status
        numeric total_amount
        varchar currency
        timestamptz expires_at
        timestamptz confirmed_at
        timestamptz cancelled_at
        varchar notification_language
        timestamptz reminded_at
        timestamptz reminded_soon_at
    }
    user_event_areas {
        uuid user_id PK
        uuid region_id FK
        numeric latitude
        numeric longitude
        timestamptz updated_at
    }
```

[View the full “Events and tickets · Data” diagram](https://images.vinnot.com/docs/diagrams/v1/en/modules-events-readme-bd2be805cec5.svg)

Deleting an account removes its events, its registrations and its notice area.
