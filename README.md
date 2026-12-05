# README #

## Metrics ##

### BC-Hotel ###
![coverage](.github/badges/jacocoBCHotel.svg)
![branches](.github/badges/branchesBCHotel.svg)

### BC-Reservation ###
![coverage](.github/badges/jacocoBCReservation.svg)
![branches](.github/badges/branchesBCReservation.svg)

### Sonar ###
[![SonarCloud](https://sonarcloud.io/images/project_badges/sonarcloud-black.svg)](https://sonarcloud.io/dashboard?id=poc-hotel)

[![Code Smells](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=code_smells)](https://sonarcloud.io/summary/new_code?id=poc-hotel)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=coverage)](https://sonarcloud.io/dashboard?id=poc-hotel)
[![Lines of Code](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=ncloc)](https://sonarcloud.io/dashboard?id=poc-hotel)
[![Duplicated Lines (%)](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=duplicated_lines_density)](https://sonarcloud.io/summary/new_code?id=poc-hotel)
[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=poc-hotel&metric=bugs)](https://sonarcloud.io/dashboard?id=poc-hotel)

## What is this service for? ##

POC of a hotel management platform built as two independently deployable bounded contexts that communicate asynchronously through Kafka (event-driven architecture with the transactional outbox pattern).

* POC with:
  * Java 25
  * Spring Boot 3.5
  * Spring Cloud (Stream/Kafka binder)
  * PostgreSQL 17 (relational) + MongoDB (informational/aggregated queries) + Redis
  * Hexagonal Architecture (ports & adapters)
  * DDD (aggregates, domain events, value objects)
  * CQRS (command handlers / query handlers / projections)
  * API-first (OpenAPI codegen for REST, AsyncAPI + Avro for events)
  * Kafka as event backbone, Avro + Schema Registry (Confluent)
  * Transactional outbox (own starter, see below)
  * Audit with Javers
  * Observability: OpenTelemetry + Grafana stack (Loki, Tempo)
  * K6 (planned, see TODO)

### Modules ###

| Module | Purpose |
|---|---|
| `hotel-core` | Shared kernel: CQRS base (commands, queries, handlers), criteria builder/filtering, exception handling, outbox domain contracts |
| `outbox-starter` | Generic transactional outbox starter: scheduler, configurable post/pre processors, pluggable repositories and publishers |
| `bc-hotel` | Bounded context for hotels and rooms (CRUD + audit + events) |
| `bc-reservation` | Bounded context for reservations, room-type inventory and informational projections (reads from Mongo) |

### Functional goals ###

- **BC-Hotel**: manage the hotel catalogue (hotels and their rooms). Every state change (`Created`/`Updated`/`Deleted`) raises a **domain event** and every aggregate version is published as a **data event** (snapshot) through the outbox pattern.
- **BC-Reservation**: manage reservations and the inventory of room types per hotel. When a reservation is created/updated/deleted, it updates room-type inventory counters and raises its own domain/data events. It also **consumes the hotel/room events from BC-Hotel** to build aggregated, query-optimized **informational projections** stored in MongoDB (read model for dashboards/queries).
- Both BCs expose REST APIs (API-first, OpenAPI), persist audit trails (Javers shadows) and publish integration events guaranteed by the transactional outbox: write to DB + event in the same local transaction, relayed asynchronously to Kafka (Avro-serialized with Schema Registry).

### Event map (AsyncAPI v1) ###

```mermaid
flowchart LR
    subgraph BC-Hotel
        H[(PostgreSQL<br/>hotels/rooms)] --> HP[Outbox publisher]
    end
    HP -->|poc.hotel.domain.v1 + poc.room.domain.v1| K{{Kafka}}
    HP -->|poc.hotel.data.v1 + poc.room.data.v1| K
    subgraph BC-Reservation
        R[(PostgreSQL<br/>reservations/inventory)] --> RP[Outbox publisher]
    end
    RP -->|poc.reservation.domain.v1 + poc.reservation.data.v1| K
    RP -->|poc.roomTypeInventory.domain.v1 + poc.roomTypeInventory.data.v1| K
    K -->|hotel/room events| C[Reservation consumers] --> M[(MongoDB<br/>informational projections)]
```

| Topic | Producer | Content |
|---|---|---|
| `poc.hotel.domain.v1` | bc-hotel | `HotelCreated` / `HotelUpdated` / `HotelDeleted` |
| `poc.hotel.data.v1` | bc-hotel | `HotelSnapshot` |
| `poc.room.domain.v1` | bc-hotel | `RoomCreated` / `RoomUpdated` / `RoomDeleted` |
| `poc.room.data.v1` | bc-hotel | `RoomSnapshot` |
| `poc.reservation.domain.v1` | bc-reservation | `ReservationCreated` / `ReservationUpdated` / `ReservationDeleted` |
| `poc.reservation.data.v1` | bc-reservation | `ReservationSnapshot` |
| `poc.roomTypeInventory.domain.v1` | bc-reservation | inventory domain events |
| `poc.roomTypeInventory.data.v1` | bc-reservation | inventory snapshots |

Contracts live in `bc-*/src/main/resources/asyncapi/v1/asyncapi.yml` (AsyncAPI + Avro schemas in `imports/`).

## Architecture ##

### Request flow (CQRS + hexagonal) ###

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant API as REST API (openapi-gen controller)
    participant APP as Application layer (Command/Query handler)
    participant DOM as Domain (aggregate)
    participant PER as Persistence adapter (JPA repository)
    participant TX as PostgreSQL
    C->>API: POST /v1/hotels
    API->>APP: CreateHotel (command)
    APP->>DOM: create() raises HotelCreated
    APP->>PER: save aggregate + outbox rows
    PER->>TX: local transaction (entity + outbox events + javers audit)
    TX-->>PER: commit
    APP-->>API: ack
    API-->>C: 201 + DTO (mapper)
```

### Outbox publication flow ###

```mermaid
sequenceDiagram
    autonumber
    participant T as OutboxPublisherTask (scheduled)
    participant R as Outbox repository
    participant DB as PostgreSQL (outbox table)
    participant PP as Post-processors (Avro serializer, headers)
    participant K as Kafka (Schema Registry)
    loop scheduled batch
        T->>R: findFirstNotPublishedSince(maxWaitTime)
        R->>DB: SELECT unpublished events
        DB-->>R: entities grouped by aggregate root
        T->>PP: per aggregate (parallelizable)
        PP->>K: serialize (Avro) + send
        K-->>PP: ack
        PP->>DB: mark published + publishedAt
    end
```

### Startup flow (both BCs) ###

```mermaid
sequenceDiagram
    autonumber
    participant APP as SpringApplication
    participant LB as Liquibase
    participant OUT as Outbox starter (auto-config)
    participant K as Kafka binder
    APP->>LB: run changelogs (if liquibase.enabled)
    APP->>OUT: register repositories + publisher task
    APP->>K: start consumers (function router) + producer factories
    APP->>APP: schedule OutboxPublisherTask
    APP-->>APP: serve REST (8080 bc-hotel / 8081 bc-reservation)
```

## How to build and run this service ##

### Pre-requisites ###

In order to build this service the following software should be installed and added to your PATH:

- Java 25 (JDK 25, e.g. Temurin)
- Apache Maven 3.9+ (or use the bundled `mvnw`)
- Docker (for local infra and integration tests: PostgreSQL, Kafka, Schema Registry, Mongo, Redis, observability)

### Building and running ###

First, run docker-compose with postgresql, kafka and observability configuration
```
cd docker 
docker-compose up -d
```
Once started, the kafka-ui (akhq) can be reached at <http://localhost:9000>.

Compile and generate the jar artifact:
```
mvn clean install
```

### BC-Hotel ###
Run the module:
```
mvn spring-boot:run -pl bc-hotel
```
Once started, the service can be reached at <http://localhost:9080> (springdoc UI: `/swagger-ui.html`).

### BC-Reservation ###
Run the module:
```
mvn spring-boot:run -pl bc-reservation
```
Once started, the service can be reached at <http://localhost:9081>.

### Hotel-core ###

Library with core utilities (CQRS base contracts, filtering/criteria helpers, shared error handling).

### Outbox-starter ###

Library with a reusable transactional outbox pattern implementation: scheduler, post/pre processors, pluggable repositories + publishers. Consumed by both bounded contexts to guarantee at-least-once event publication after DB commit.

## Coverage ##

Run coverage with maven (docker-compose is not needed but the Docker daemon is required, ITs use Testcontainers):
```
mvn clean verify
```

Run sonar (requires SONAR_TOKEN):
```
mvn sonar:sonar -Dsonar.token={{SONAR_TOKEN}}
```

Open `target/site/jacoco/index.html` on every module and check coverage.

## Observability ##

We use the grafana stack to monitor the application: loki, tempo, grafana.

We deploy the stack using docker compose.

Open grafana in http://localhost:3000. You can view logs with Loki, metrics and traces with tempo.

### OpenTelemetry Collector ###
We provide an OpenTelemetry Collector configuration on docker-compose to collect traces and metrics from services and send them to tempo and loki.

The collector can be reached at grpc://localhost:4317

You can find the configuration file at docker/observability/tempo/tempo.yaml

You must download the OpenTelemetry javaagent jar from https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases and place it in USER_HOME/Downloads/opentelemetry-javaagent_2.21.0.jar and set in run configuration

```
    <envs>
      <env name="OTEL_EXPORTER" value="otlp_span" />
      <env name="OTEL_EXPORTER_OTLP_ENDPOINT" value="grpc://localhost:4317" />
      <env name="OTEL_EXPORTER_OTLP_INSECURE" value="true" />
      <env name="OTEL_EXPORTER_OTLP_PROTOCOL" value="grpc" />
      <env name="OTEL_LOGS_EXPORTER" value="none" />
      <env name="OTEL_RESOURCE_ATTRIBUTES" value="service.name=bc-hotel" />
      <env name="OTEL_METRICS_EXPORTER" value="none" />
    </envs>
    <option name="MAIN_CLASS_NAME" value="com.reservation.ReservationApplication" />
    <module name="bc-reservation" />
    <option name="VM_PARAMETERS" value="-javaagent:$USER_HOME$/Downloads/opentelemetry-javaagent_2.21.0.jar" />
    <option name="WORKING_DIRECTORY" value="$PROJECT_DIR$/bc-reservation" />
```

## Liquibase ## 

Generate changeLog from current database from parent project. Change the configuration of objective database in pom.xml

```
<plugin>
    <groupId>org.liquibase</groupId>
    <artifactId>liquibase-maven-plugin</artifactId>
    <version>${liquibase.version}</version>
    <configuration>
        <driver>org.postgresql.Driver</driver>
        <url>jdbc:postgresql://localhost:5533/reservation-db</url>
        <username>admin</username>
        <password>admin</password>
        <outputChangeLogFile>bc-reservation/src/main/resources/liquibase-outputChangeLog.xml</outputChangeLogFile>
    </configuration>
    <dependencies>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <version>${postgres.version}</version>
        </dependency>
    </dependencies>
</plugin>
```

Run

```
mvn liquibase:generateChangeLog
```

NOTE: It doesn't work from the bc-reservation project because it can't find the driver.

## Performance test with k6 ## 

TODO
