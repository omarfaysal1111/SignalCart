# Data Model

CartSignal currently persists two related lifecycle states of a cart.

## Entity Diagram

```mermaid
erDiagram
    WAITING_ROOM_CARTS {
        UUID id PK
        STRING visitor_id UK
        STRING email
        DOUBLE cart_value
        STRING source
        DATETIME last_updated_at
    }

    ABANDONED_CARTS {
        UUID id PK
        STRING visitor_id
        STRING email
        DOUBLE cart_value
        STRING source
        DATETIME abandoned_at
    }
```

## Notes

- `waiting_room_carts` stores the most recent active cart state for each visitor
- `visitor_id` is unique in the waiting-room table and acts as the upsert key
- `abandoned_carts` stores promoted historical records after inactivity
- both entities use generated UUID primary keys
