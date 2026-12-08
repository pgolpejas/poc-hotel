# POC Hotel

## Metrics

### BC-Hotel
![coverage](.github/badges/jacocoBCHotel.svg)
![branches](.github/badges/branchesBCHotel.svg)

### BC-Reservation
![coverage](.github/badges/jacocoBCReservation.svg)
![branches](.github/badges/branchesBCReservation.svg)

### BC-Masters
![coverage](.github/badges/jacocoBCMasters.svg)
![branches](.github/badges/branchesBCMasters.svg)

### Inbox Starter
![coverage](.github/badges/jacocoInboxStarter.svg)
![branches](.github/badges/branchesInboxStarter.svg)

### SonarCloud
[![SonarCloud](https://sonarcloud.io/images/project_badges/sonarcloud-black.svg)](https://sonarcloud.io/dashboard?id=poc-hotel)

[![Code Smells](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=code_smells)](https://sonarcloud.io/summary/new_code?id=poc-hotel)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=coverage)](https://sonarcloud.io/dashboard?id=poc-hotel)
[![Lines of Code](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=ncloc)](https://sonarcloud.io/dashboard?id=poc-hotel)
[![Duplicated Lines (%)](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=duplicated_lines_density)](https://sonarcloud.io/summary/new_code?id=poc-hotel)
[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=bugs)](https://sonarcloud.io/dashboard?id=poc-hotel)

## Overview

POC Hotel is an event-driven hotel and reservation platform composed of three independently deployable bounded contexts. They expose REST APIs and exchange Avro events through Kafka using a transactional outbox.

The codebase uses Java 25, Spring Boot 4.1, Spring Cloud Stream, PostgreSQL, MongoDB, Redis, Kafka in KRaft mode, Schema Registry, OpenAPI, AsyncAPI, and Avro. The services follow hexagonal architecture, DDD, and CQRS patterns.

## Modules

| Module | Responsibility |
|---|---|
| `bc-masters` | Manage country, administrative division, and municipality master data; persist changes and publish master-data snapshots. |
| `bc-hotel` | Manage hotels and rooms; validate addresses against locally consumed master data and publish hotel and room events. |
| `bc-reservation` | Manage reservations and room-type inventory; consume hotel, room, reservation, and country events to maintain query projections. |
| `hotel-core` | Shared CQRS contracts, pagination and criteria helpers, domain-event utilities, and common API error handling. |
| `inbox-starter` | Optional idempotent-consumer starter with PostgreSQL and MongoDB adapters. |
| `e2e-tests` | Optional Karate black-box tests for the master-data-to-reservation flow, enabled by the Maven `e2e` profile. |

The transactional outbox is provided by the `scs-outbox-jdbc-starter` dependency; it is not a source module in this repository.

## Architecture

```mermaid
flowchart LR
    Client[REST clients]

    subgraph Masters[BC-Masters]
        MastersAPI[Master-data API]
        MastersDB[(PostgreSQL<br/>master data + outbox)]
        MastersAPI --> MastersDB
    end

    subgraph Hotel[BC-Hotel]
        HotelAPI[Hotel and room API]
        HotelDB[(PostgreSQL<br/>hotels + outbox + master projections)]
        HotelAPI --> HotelDB
    end

    subgraph Reservation[BC-Reservation]
        ReservationAPI[Reservation and inventory API]
        ReservationDB[(PostgreSQL<br/>reservations + inventory + outbox)]
        Redis[(Redis<br/>hotel and room projections)]
        Mongo[(MongoDB<br/>informational reservation projection)]
        ReservationAPI --> ReservationDB
    end

    Kafka{{Kafka / KRaft<br/>Avro + Schema Registry}}
    Client --> MastersAPI
    Client --> HotelAPI
    Client --> ReservationAPI
    MastersDB --> Kafka
    Kafka -->|master snapshots| HotelDB
    Kafka -->|country snapshots| Mongo
    HotelDB -->|hotel and room snapshots| Kafka
    Kafka -->|hotel and room snapshots| Redis
    Kafka -->|reservation, room and master projections| Mongo
    Kafka -->|reservation and inventory events| ReservationDB
    ReservationDB --> Kafka
```

PostgreSQL is authoritative for each bounded context. `bc-hotel` stores consumed master data in its own PostgreSQL projection so request validation does not depend on a synchronous call to `bc-masters`. `bc-reservation` maintains separate Redis hotel and room projections and uses PostgreSQL and MongoDB for informational reservation queries.

Each outbox write is committed with its aggregate change in the same PostgreSQL transaction; a scheduled publisher sends the events to Kafka. Event contracts are defined in the bounded contexts' `src/main/resources/asyncapi/v1/asyncapi.yml` files, with Avro schemas in their `imports/` directories.

### Kafka topics

The local and integration-test Compose configurations create the primary event topics below as compacted topics.

#### Compacted event topics

| Topic | Producer | Consumers |
|---|---|---|
| `poc.masters.country.v1` | `bc-masters` | `bc-hotel`, `bc-reservation` |
| `poc.masters.administrativeDivision.v1` | `bc-masters` | `bc-hotel` |
| `poc.masters.municipality.v1` | `bc-masters` | `bc-hotel` |
| `poc.hotel.v1` | `bc-hotel` | `bc-reservation` |
| `poc.room.v1` | `bc-hotel` | `bc-reservation` |
| `poc.reservation.v1` | `bc-reservation` | `bc-reservation` informational projection |
| `poc.roomTypeInventory.v1` | `bc-reservation` | No consumer in this repository; available to downstream subscribers |

#### Dead-letter queues (DLQs)

Every Kafka input binding has its own DLQ. With the current `maxAttempts: 3` setting, a record gets three attempts
in total (the initial delivery and up to two retries). The exponential backoff starts at 1 second and doubles to
2 seconds; the configured 10-second maximum is a cap and is not reached with three attempts. Once all attempts
fail, the Kafka binder publishes the failed record to that binding's DLQ.

Topic auto-creation is disabled in the applications, so primary and DLQ topics must be provisioned explicitly.
The local and integration-test Compose files create the nine DLQs with one partition and include them in Kafka
readiness checks. Other environments must provision the listed topics with their required replication, partition,
retention, and ACL settings. The DLQs are not configured as compacted topics.

| Context / input binding | DLQ topic |
|---|---|
| `bc-hotel.handleHotel-in-0` | `poc.hotel.v1.dlq.group-hotel-consumer` |
| `bc-hotel.handleRoom-in-0` | `poc.room.v1.dlq.group-room-consumer` |
| `bc-hotel.handleMasterCountry-in-0` | `poc.masters.country.v1.dlq.group-hotel-master-country-consumer` |
| `bc-hotel.handleMasterAdministrativeDivision-in-0` | `poc.masters.administrativeDivision.v1.dlq.group-hotel-master-administrative-division-consumer` |
| `bc-hotel.handleMasterMunicipality-in-0` | `poc.masters.municipality.v1.dlq.group-hotel-master-municipality-consumer` |
| `bc-reservation.handleHotel-in-0` | `poc.hotel.v1.dlq.group-reservation-hotel-projection` |
| `bc-reservation.handleRoom-in-0` | `poc.room.v1.dlq.group-reservation-room-projection` |
| `bc-reservation.handleReservation-in-0` | `poc.reservation.v1.dlq.group-reservation-consumer` |
| `bc-reservation.handleMasterCountry-in-0` | `poc.masters.country.v1.dlq.group-reservation-master-country-consumer` |

The repository does not include an automated DLQ replay tool. For recovery, identify the binding and root cause,
inspect the record with schema-aware tooling, fix and verify the consumer, then replay deliberately to its original
topic while preserving the Kafka key, headers, and stable `eventId`. Do not replay Avro values as raw console text.
Confirm the replay was applied and monitor the DLQ afterwards. A failed handler rolls back its Inbox claim, allowing
a retry; an already processed event remains deduplicated for the same consumer. Side effects outside the Inbox
transaction still need to be idempotent.

### Inbox idempotency

All nine Kafka consumers in `bc-hotel` and `bc-reservation` pass each event through `inbox-starter` before applying
their handler. The Inbox key is `(consumer_id, idempotence_id)`: `idempotence_id` comes from the event's stable
`eventId`, while `consumer_id` is the consumer group's stable identity. Re-delivery to the same consumer is skipped;
the same event can still be processed by a different consumer group.

PostgreSQL is the default Inbox backend. All five `bc-hotel` consumers and three `bc-reservation` consumers store
claims in their context's PostgreSQL database using the Liquibase `0000000000004-inbox` migration. The
`bc-reservation.handleMasterCountry` consumer explicitly uses the MongoDB adapter; its claim and country projection
share a Mongo transaction, so MongoDB must run as a replica set or sharded cluster.

The handler runs in the selected backend's transaction. This does not make Redis writes or writes to another
database atomic with a PostgreSQL Inbox claim. Such handlers must remain idempotent if a process stops after an
external write but before the Inbox transaction commits.

### Transactional outbox

The outbox is the producer-side counterpart to the Inbox: it stores an event with the aggregate change in the same
PostgreSQL transaction, then publishes pending records asynchronously to Kafka. It is implemented by the external
`scs-outbox-jdbc-starter` dependency, not by a source module in this repository. Each bounded context lists the
output bindings captured by the starter; its configured publisher scheduler runs every 3 seconds:

| Bounded context | Captured output bindings |
|---|---|
| `bc-masters` | `country-out-0`, `administrative-division-out-0`, `municipality-out-0` |
| `bc-hotel` | `hotel-out-0`, `room-out-0` |
| `bc-reservation` | `reservation-out-0`, `roomTypeInventory-out-0` |

The database changelogs provision the outbox storage. Downstream consumers should still be idempotent; this
configuration alone should not be treated as an exactly-once delivery guarantee. Retry, retention, and cleanup
behavior are owned by the outbox library and should be checked against the deployed library version.

### Event architecture and envelope

Each compacted topic carries Avro aggregate events: a lifecycle action (`Created`, `Updated`, or `Deleted`) together with the aggregate's current snapshot when it exists. The current design uses one topic per aggregate type, not separate `*.domain.v1` and `*.data.v1` topics. On create and update, `state` contains the complete post-change snapshot; on delete, `state` is `null`. `changes` records the changed fields for consumers that need a concise diff.

```mermaid
sequenceDiagram
    participant API as Service/API
    participant Aggregate
    participant DB as PostgreSQL
    participant Outbox as Outbox publisher
    participant Kafka
    participant Consumer
    participant Projection as Consumer projection

    API->>Aggregate: Execute command
    Aggregate->>DB: Save state and outbox event in one transaction
    Outbox->>Kafka: Publish Avro value, key = aggregateId
    Kafka->>Consumer: Deliver event from compacted topic
    Consumer->>Projection: Apply state or deletion
```

The Avro value has a common envelope across hotel, room, reservation, inventory, and master-data events. The `state` fields inside it are entity-specific and defined in the AsyncAPI/Avro contracts.

| Avro field | Meaning |
|---|---|
| `eventId` | Unique identifier for this event; useful for tracing and consumer deduplication. |
| `eventType` | Lifecycle action, such as `HotelCreated`, `ReservationUpdated`, or `RoomDeleted`. |
| `aggregateId` | Identifier of the aggregate that changed. It is also used as the Kafka record key. |
| `occurredOn` | Event time encoded as Avro `timestamp-millis` (milliseconds since the Unix epoch). |
| `triggeredBy` | User, process, or service that triggered the change. |
| `version` | Aggregate version associated with this event; creation starts at `0` and subsequent changes increment it. |
| `changes` | Changed-field list. Each item has `field`, `oldValue`, and `newValue`; the values are strings or `null`. It is empty when there is no field diff. |
| `traits` | Optional string map for context not present in the state. For example, `RoomDeleted` includes `hotelId` here because deleted events have no state. |
| `state` | Full post-change aggregate snapshot for create/update; `null` for deletion. Its schema varies by aggregate type. |

Kafka record headers supplement the Avro value:

| Header | Meaning |
|---|---|
| `event_id` | Copy of `eventId`. |
| `event_type` | Copy of `eventType`, available to routing and monitoring without decoding the payload. |
| `entity_type` | Aggregate type, such as `Hotel`, `Room`, or `Reservation`. |
| `occurred_on` | Event time formatted as an ISO-8601 UTC instant. |
| `schema_version` | Event contract version; currently `1`. |

Example `HotelCreated` record (the key and headers are Kafka metadata, separate from the Avro value):

```json
{
  "topic": "poc.hotel.v1",
  "key": "a1a97f69-7fa0-4301-b498-128d78860828",
  "headers": {
    "event_id": "d7a97f69-7fa0-4301-b498-128d78860828",
    "event_type": "HotelCreated",
    "entity_type": "Hotel",
    "occurred_on": "2026-12-08T10:00:00Z",
    "schema_version": "1"
  },
  "value": {
    "eventId": "d7a97f69-7fa0-4301-b498-128d78860828",
    "eventType": "HotelCreated",
    "aggregateId": "a1a97f69-7fa0-4301-b498-128d78860828",
    "occurredOn": 1796724000000,
    "triggeredBy": "service:hotel-api",
    "version": 0,
    "changes": [],
    "traits": null,
    "state": {
      "id": "a1a97f69-7fa0-4301-b498-128d78860828",
      "name": "E2E Hotel",
      "address": "1 E2E Street",
      "city": "Madrid",
      "state": "Madrid",
      "country": "ES",
      "postalCode": "28001"
    }
  }
}
```

The Kafka key groups records for an aggregate into the same partition and is the compaction key. Compaction retains the latest record per key, so these topics distribute current aggregate state and deletion markers; they are not an immutable event-history store. The database audit trail is separate. Event schemas and examples are maintained in the `bc-*/src/main/resources/asyncapi/v1/` contracts and the E2E scenario.

### End-to-end flow

```mermaid
sequenceDiagram
    autonumber
    participant Client
    participant Masters as BC-Masters
    participant Kafka
    participant Hotel as BC-Hotel
    participant Reservation as BC-Reservation
    participant Stores as PostgreSQL / Redis / MongoDB

    Client->>Masters: Create master data
    Masters->>Stores: Persist master data and outbox
    Masters-->>Kafka: Publish compacted master snapshots
    Kafka-->>Hotel: Consume master snapshots
    Hotel->>Stores: Update local master-data projection
    Client->>Hotel: Create hotel and room
    Hotel->>Stores: Persist hotel/room and outbox
    Hotel-->>Kafka: Publish hotel and room events
    Kafka-->>Reservation: Update hotel and room projections
    Client->>Reservation: Create room-type inventory
    Client->>Reservation: Create reservation
    Reservation->>Stores: Persist reservation and reserve inventory
    Reservation-->>Kafka: Publish reservation and inventory events
    Kafka-->>Reservation: Update informational projections
    Client->>Reservation: Search informational reservation
    Reservation-->>Client: Reservation with hotel and room data
```

## Local development

### Prerequisites

- JDK 25
- Maven 3.9+ (or the included Maven Wrapper)
- Docker with Docker Compose

Start the local infrastructure:

```bash
docker compose -f docker/docker-compose.yml up -d
```

The Compose stack includes PostgreSQL, Redis, MongoDB, Kafka in KRaft mode, Schema Registry, AKHQ, and observability components. Kafka and Schema Registry are available at `localhost:19092` and `localhost:8081`; AKHQ is at <http://localhost:9900>.
PostgreSQL host ports are bound to `127.0.0.1` only. The `admin/admin` credentials are for local development and must not be reused in a shared or production environment.

Build the project and run the services from separate terminals:

```bash
mvn clean install
mvn -pl bc-masters spring-boot:run
mvn -pl bc-hotel spring-boot:run
mvn -pl bc-reservation spring-boot:run
```

| Service | Port | API documentation |
|---|---:|---|
| `bc-masters` | 9082 | `/swagger-ui.html` |
| `bc-hotel` | 9080 | `/swagger-ui.html` |
| `bc-reservation` | 9081 | `/swagger-ui.html` |

Stop the infrastructure with `docker compose -f docker/docker-compose.yml down`.

## Tests

Run unit and integration tests:

```bash
mvn clean verify
```

Integration tests use Docker Compose and require Docker to be available.

Run the black-box Karate end-to-end flow (also run by the dedicated GitHub Actions job):

```bash
mvn -B -Pe2e -pl e2e-tests -am \
  -DskipUnitTests=true \
  -Dfailsafe.failIfNoSpecifiedTests=false \
  -Dit.test=HotelReservationFlowIT \
  verify
```

The E2E scenario creates master data first, then a hotel, room, inventory, and reservation. It verifies the REST responses, compacted Kafka events, inventory update, and the final informational response containing the hotel and room.
E2E uses its own loopback-only ports (PostgreSQL `5535-5537`, Redis `16379`, MongoDB `31011`, Kafka `29092`, and Schema Registry `18081`) and application ports `19080-19082`, so it can run alongside the local development Compose stack.

Generate a SonarCloud analysis with `SONAR_TOKEN` configured:

```bash
mvn sonar:sonar -Dsonar.token="$SONAR_TOKEN"
```

## Observability ##

The local observability stack is Grafana, Loki, Prometheus and Tempo 3.1.0. Prometheus scrapes Micrometer metrics from each service, the `des` Spring profile sends application logs directly to Loki, and the OpenTelemetry Java agent exports traces to Tempo over OTLP/gRPC.

### Start BC apps with observability in IntelliJ ###

Prerequisites: Docker Compose, JDK 25, and Maven dependencies imported in IntelliJ. The committed run configurations use the OpenTelemetry Java agent version declared by the root `pom.xml` (`otel.version`, currently `2.34.0`); Maven resolves it under `~/.m2`, so no manual download into `~/Downloads` is required.

Start the infrastructure from the repository root:

```shell
docker compose -f docker/docker-compose.yml up -d hotel-db reservation-db reservation-mongodb redis kafka-broker-1 schema-registry loki-local prometheus-local tempo-local grafana-local
```

In IntelliJ, select **HotelApplication OBS** or **ReservationApplication OBS** and click **Run**. Both configurations activate the `des` profile and export traces to the local Tempo OTLP/gRPC receiver at `127.0.0.1:4317`. Hotel runs as `bc-hotel` on port `9080`; Reservation runs as `bc-reservation` on port `9081`.
The development MongoDB replica set is unauthenticated, bound to `127.0.0.1:31010`, and configured as a direct single-node connection for the host application; do not expose this local configuration to an untrusted network.

### Verify logs, metrics and traces ###

Generate a request for each application you start and confirm it is healthy:

```shell
curl -fsS http://localhost:9080/actuator/health
curl -fsS http://localhost:9081/actuator/health
```

Then verify each signal:

- **Traces:** open Grafana at <http://localhost:3001>, go to **Explore → Tempo**, search for `bc-hotel` or `bc-reservation`, and run the query. Health requests should appear as HTTP server spans.
- **Metrics:** open Prometheus at <http://localhost:9090/targets>; each running application should be **UP**. Query `up{job="bc-hotel"}` or `up{job="bc-reservation"}` and expect `1`. Scrape endpoints are <http://localhost:9080/actuator/prometheus> and <http://localhost:9081/actuator/prometheus>.
- **Logs:** in Grafana **Explore → Loki**, query `{app="bc-hotel"}` or `{app="bc-reservation"}`. Startup and request logs should be present; the `des` profile enables the Loki appender.

Grafana is provisioned with Prometheus, Tempo and Loki datasources. The Compose host ports are Grafana `3001`, Prometheus `9090`, Loki `3100`, and Tempo OTLP/gRPC `4317` (Tempo's HTTP port is `3110`). Prometheus targets use the application ports `9080` (BC-Hotel) and `9081` (BC-Reservation).
