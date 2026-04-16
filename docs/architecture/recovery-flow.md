# Recovery Flow

This flow captures the runtime behavior from incoming cart signal to recovery-email generation.

## Sequence Diagram

```mermaid
sequenceDiagram
    participant Client as Tracker client
    participant API as IngestionController
    participant Service as IngestionService
    participant Waiting as waiting_room_carts
    participant Scheduler as CartTransitionScheduler
    participant Abandoned as abandoned_carts
    participant Email as EmailRecoveryService

    Client->>API: POST tracker event
    API->>Service: handleTrackerEvent(...)
    Service->>Waiting: insert or update by visitorId
    API-->>Client: 200 OK

    loop every 5 seconds
        Scheduler->>Waiting: load rows older than threshold
        Waiting-->>Scheduler: stale carts
        Scheduler->>Abandoned: save promoted carts
        Scheduler->>Waiting: delete promoted rows
        Note over Scheduler,Abandoned: transaction commits here
        Scheduler->>Email: processAndLogEmail(cart)
    end
```

## Important Design Note

The scheduler intentionally separates persistence and email work. Promotion happens in a transaction, and email processing runs after that commit path completes. This prevents email-side failures from rolling back successfully promoted carts.
