# POC Hotel

## Metrics

### BC-Hotel
![coverage](.github/badges/jacocoBCHotel.svg)
![branches](.github/badges/branchesBCHotel.svg)

### BC-Reservation
![coverage](.github/badges/jacocoBCReservation.svg)
![branches](.github/badges/branchesBCReservation.svg)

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
| `bc-reservation` | Manage reservations and room-type inventory; consume hotel, room, reservation, inventory, and country events to maintain query projections. |
| `hotel-core` | Shared CQRS contracts, pagination and criteria helpers, domain-event utilities, and common API error handling. |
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

The local and E2E Compose configurations create these compacted topics:

| Topic | Producer | Consumers |
|---|---|---|
| `poc.masters.country.v1` | `bc-masters` | `bc-hotel`, `bc-reservation` |
| `poc.masters.administrativeDivision.v1` | `bc-masters` | `bc-hotel` |
| `poc.masters.municipality.v1` | `bc-masters` | `bc-hotel` |
| `poc.hotel.v1` | `bc-hotel` | `bc-reservation` |
| `poc.room.v1` | `bc-hotel` | `bc-reservation` |
| `poc.reservation.v1` | `bc-reservation` | `bc-reservation` informational projection |
| `poc.roomTypeInventory.v1` | `bc-reservation` | `bc-reservation` |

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

Generate a SonarCloud analysis with `SONAR_TOKEN` configured:

```bash
mvn sonar:sonar -Dsonar.token="$SONAR_TOKEN"
```

## Observability

The local Compose stack includes the project's Grafana, Loki, and Tempo components. Open Grafana at <http://localhost:3000>. OpenTelemetry Java agent settings are configurable through the service environment.
