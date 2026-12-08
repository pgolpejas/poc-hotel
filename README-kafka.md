# Kafka local development

## Local stack

The local Kafka broker runs in **KRaft mode**; ZooKeeper is not used. Start the broker, Schema Registry, schema importer, and AKHQ from the repository root:

```bash
docker compose -f docker/docker-compose.yml up -d \
  kafka-broker-1 schema-registry schema-registry-import akhq-local
```

From the host, Kafka is available at `localhost:19092`, Schema Registry at <http://localhost:8081>, and AKHQ at <http://localhost:9900>. The Compose network uses the internal Kafka address `kafka-broker-1:9092`.

The Kafka container creates the compacted event topics and the consumer DLQs. Their current names and producer/consumer ownership are listed in [README.md](README.md#kafka-topics). Do not use the historical `*.domain.v1` and `*.data.v1` topic names shown in older examples.

## Event and schema contracts

The bounded contexts' AsyncAPI definitions and Avro files are the source of truth:

- `bc-masters/src/main/resources/asyncapi/v1/asyncapi.yml`
- `bc-hotel/src/main/resources/asyncapi/v1/asyncapi.yml`
- `bc-reservation/src/main/resources/asyncapi/v1/asyncapi.yml`

The current event envelope, headers, and compacted snapshot semantics are described in [README.md](README.md#event-architecture-and-envelope). The local `schema-registry-import` service registers the Avro schemas from the Docker build context; it is started after Schema Registry is healthy. Update the AsyncAPI definition and its referenced Avro files together when changing a contract.

Do not copy the old manual Schema Registry requests or Maven plugin example from this guide: they refer to removed reservation domain/data schemas and omit the current hotel, room, master-data, and room-type-inventory contracts.
