# Inbox Starter

Spring Boot starter that discards redelivered events using a stable consumer ID and the event's `eventId`.
It provides PostgreSQL and MongoDB adapters. The business handler runs in the selected database transaction
with the inbox insert, so a failed handler rolls back the claim and can be retried.

## Usage

Add the `inbox-starter` artifact and the Spring JDBC or Spring Data MongoDB dependency for each backend in use.
Enable Inbox and annotate each Spring `@Bean` consumer with `@InboxConsumer`. The aspect reads the payload's
`eventId` and invokes the matching named adapter (`postgresqlInboxProcessor` or `mongoInboxProcessor`) with the
configured stable consumer ID. PostgreSQL is the default backend.

```java
@Bean
@InboxConsumer(consumerId = "reservation-hotel-projection")
Consumer<Message<ReservationEvent>> reservationConsumer() {
  return message -> handleEvent(message.getPayload());
}
```

Select MongoDB explicitly for a consumer whose side effects use MongoDB:

```java
@InboxConsumer(consumerId = "country-projection", backend = InboxConsumer.Backend.MONGODB)
```

Duplicate messages do not invoke the consumer body. A handler exception propagates and rolls back the inbox insert.
Handler writes must use the selected database and transaction manager; this does not make external HTTP calls or
other database writes atomic. In an application using both adapters, select the backend matching each handler's
transactional database.

## PostgreSQL

See `examples/application-postgresql.yml`. The schema is a regular table with a unique primary key on
`(consumer_id, idempotence_id)`. Set `inbox.postgresql.initialize-schema=true` for local development;
production deployments should apply `db/inbox/schema-postgresql.sql` through their migration tool.

## MongoDB

See `examples/application-mongodb.yml`. The starter creates a unique compound index on
`(consumerId, idempotenceId)` before processing. MongoDB transactions require a replica set or a sharded
cluster. The configured MongoDB transaction manager is used for both the inbox insert and handler writes.

## Identity and scope

`eventId` must be stable across redeliveries. `consumerId` identifies one logical effect, not a pod or
consumer instance; otherwise different replicas could process the same event independently.

The starter does not purge records automatically. Retain them for at least the maximum broker redelivery
and event-replay window; pruning sooner permits an old event to be processed again.
