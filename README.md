# CartSignal

CartSignal is a Spring Boot backend for recovering abandoned e-commerce carts. It accepts tracker events from a storefront, keeps active carts in a temporary waiting room, promotes stale carts into an abandoned state, and generates a recovery email workflow once a cart has gone inactive.

The project is intentionally small and easy to reason about: one API, two persistence models, one scheduler, and one email-generation pipeline. That makes it a good foundation for a production-ready cart recovery service or a portfolio backend that demonstrates event ingestion, transactional promotion, and asynchronous-style follow-up work.

## Why This Project Exists

Cart abandonment is a common revenue leak in e-commerce systems. CartSignal is built around a simple recovery loop:

- accept cart activity quickly without blocking the storefront
- keep the latest cart state per visitor
- detect inactivity after a configurable window
- promote the cart into an abandoned-cart record
- trigger a recovery message workflow

## Architecture Files

The architecture is documented in dedicated source files and embedded below in this README:

- [`docs/architecture/overview.md`](docs/architecture/overview.md)
- [`docs/architecture/recovery-flow.md`](docs/architecture/recovery-flow.md)
- [`docs/architecture/data-model.md`](docs/architecture/data-model.md)

The operational source-of-truth in code lives here:

- `src/main/java/com/cartsignal/ingestion/controller/IngestionController.java`
- `src/main/java/com/cartsignal/ingestion/service/IngestionService.java`
- `src/main/java/com/cartsignal/ingestion/service/CartTransitionScheduler.java`
- `src/main/java/com/cartsignal/communication/service/EmailRecoveryService.java`
- `src/main/java/com/cartsignal/utils/SpintaxParser.java`

## Embedded Architecture

### System Overview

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

### Promotion And Recovery Flow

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

### Persistence Model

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

## How It Works

### 1. Event ingestion

The API receives storefront cart activity on:

`POST /api/v1/track/abandonment`

Each request is mapped into `TrackerEventRequest` and delegated immediately to `IngestionService`. The controller returns `200 OK` right away so the frontend tracker stays lightweight.

### 2. Waiting-room upsert

`IngestionService` uses `visitorId` as the logical upsert key.

- if the visitor already exists, the cart row is refreshed
- if a new email is missing, the previously captured email is preserved
- `cartValue` and `lastUpdatedAt` are updated on every event
- if the visitor does not exist yet, a new `WaitingRoomCart` row is created

### 3. Abandonment promotion

`CartTransitionScheduler` runs every 5 seconds.

- any waiting-room cart older than 10 seconds is considered abandoned in the current dev configuration
- stale rows are copied into `abandoned_carts`
- original waiting-room rows are deleted after promotion
- email dispatch happens after the database transaction commits

That transaction boundary is an important design detail: email generation failure should not undo successful persistence.

### 4. Recovery email generation

`EmailRecoveryService` currently generates a recovery email and logs it to stdout.

- the message template uses Spintax for randomized phrasing
- placeholders such as `{{email}}` and `{{cartValue}}` are filled with real cart data
- the current output is console-based, which makes local verification easy
- the service is ready to be replaced with a real mail transport later

## Tech Stack

- Java 17
- Spring Boot 3.2.5
- Spring Web
- Spring Data JPA
- PostgreSQL
- Lombok
- Maven

## Project Structure

```text
src/main/java/com/cartsignal
|-- CartSignalApplication.java
|-- communication/
|   `-- service/
|       `-- EmailRecoveryService.java
|-- ingestion/
|   |-- controller/
|   |   `-- IngestionController.java
|   |-- domain/
|   |   |-- AbandonedCart.java
|   |   `-- WaitingRoomCart.java
|   |-- dto/
|   |   `-- TrackerEventRequest.java
|   |-- repository/
|   |   |-- AbandonedCartRepository.java
|   |   `-- WaitingRoomCartRepository.java
|   `-- service/
|       |-- CartTransitionScheduler.java
|       `-- IngestionService.java
`-- utils/
    `-- SpintaxParser.java
```

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.9+
- PostgreSQL running locally

### 1. Create the database

```sql
CREATE DATABASE cartsignal;
```

### 2. Review local configuration

The default local configuration in `src/main/resources/application.properties` expects:

- host: `localhost`
- port: `5432`
- database: `cartsignal`
- username: `postgres`
- password: `root`

If your local PostgreSQL setup differs, update `application.properties` before running the service.

### 3. Start the application

```bash
mvn spring-boot:run
```

The API will start on:

`http://localhost:8080`

### 4. Send a tracker event

```bash
curl -X POST http://localhost:8080/api/v1/track/abandonment \
  -H "Content-Type: application/json" \
  -d '{
    "visitorId": "visitor-123",
    "email": "shopper@example.com",
    "cartValue": 129.99,
    "source": "web"
  }'
```

Expected behavior:

- the response is `200 OK`
- a row appears in `waiting_room_carts`
- after 10+ seconds of inactivity, the scheduler promotes the row
- a recovery email is printed to the application logs

## Useful Local Verification Queries

```sql
SELECT id, visitor_id, email, cart_value, source, last_updated_at
FROM waiting_room_carts
ORDER BY last_updated_at DESC;
```

```sql
SELECT id, visitor_id, email, cart_value, source, abandoned_at
FROM abandoned_carts
ORDER BY abandoned_at DESC;
```

```sql
SELECT visitor_id, last_updated_at
FROM waiting_room_carts
WHERE last_updated_at < NOW() - INTERVAL '10 seconds';
```

## Manual Testing

There is a local test console at `test.html` that can be opened in the browser for fast manual validation.

It is useful for:

- firing single tracker events
- testing upsert behavior
- simulating batch traffic
- walking through the full abandonment lifecycle
- previewing the Spintax email workflow

## Current Behavior And Constraints

- the abandonment threshold is tuned for development: 10 seconds
- the scheduler runs every 5 seconds
- email delivery is not yet connected to a real provider
- there is no authentication or rate limiting on the ingestion endpoint
- request validation is intentionally minimal right now
- `spring.jpa.hibernate.ddl-auto=update` is convenient for local development but should be replaced with controlled migrations in production

## Suggested Next Steps

- externalize scheduler timing into configuration
- replace console email generation with SMTP or SendGrid
- add request validation and structured error handling
- add database migrations with Flyway or Liquibase
- add focused integration tests for ingestion and scheduler promotion
- introduce observability around promotions, skips, and email failures

## License

No license file is currently present in this repository. Add one if you plan to distribute or open-source the project.
