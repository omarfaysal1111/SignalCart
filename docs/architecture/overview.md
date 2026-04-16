# Architecture Overview

CartSignal is a modular monolith built around a simple cart-recovery pipeline:

- ingest tracker events from a storefront or test client
- persist the freshest cart state per visitor in `waiting_room_carts`
- promote stale carts into `abandoned_carts`
- trigger email generation after the promotion transaction commits

## Diagram

```mermaid
flowchart LR
    Browser["Storefront tracker or test client"] --> Controller["IngestionController<br/>POST /api/v1/track/abandonment"]
    Controller --> Service["IngestionService<br/>upsert by visitorId"]
    Service --> WaitingRepo["WaitingRoomCartRepository"]
    WaitingRepo --> WaitingDB[("waiting_room_carts")]

    Scheduler["CartTransitionScheduler<br/>@Scheduled every 5s"] --> WaitingRepo
    Scheduler --> AbandonedRepo["AbandonedCartRepository"]
    AbandonedRepo --> AbandonedDB[("abandoned_carts")]

    Scheduler --> Email["EmailRecoveryService"]
    Email --> Spintax["SpintaxParser"]
    Email --> Console["stdout today<br/>SendGrid/SMTP later"]
```

## Key Components

- `IngestionController`: receives tracker events and returns `200 OK` immediately
- `IngestionService`: performs upsert behavior keyed by `visitorId`
- `CartTransitionScheduler`: finds stale carts, promotes them, and starts recovery handling
- `EmailRecoveryService`: renders a recovery email from a template
- `SpintaxParser`: randomizes phrasing while preserving double-brace placeholders
