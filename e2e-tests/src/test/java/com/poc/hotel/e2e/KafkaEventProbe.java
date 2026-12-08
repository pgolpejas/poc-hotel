package com.poc.hotel.e2e;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;

public final class KafkaEventProbe {

  private static final Duration EVENT_TIMEOUT = Duration.ofSeconds(45);
  private static final Duration ASSIGNMENT_TIMEOUT = Duration.ofSeconds(30);
  private static final List<String> TOPICS = List.of(
      "poc.hotel.v1", "poc.room.v1", "poc.roomTypeInventory.v1", "poc.reservation.v1",
      "poc.masters.country.v1", "poc.masters.administrativeDivision.v1",
      "poc.masters.municipality.v1");
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private static KafkaEventProbe activeProbe;

  private final KafkaConsumer<String, GenericRecord> consumer;
  private final List<ConsumerRecord<String, GenericRecord>> pendingEvents = new ArrayList<>();

  private KafkaEventProbe() {
    final Properties properties = new Properties();
    properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:29092");
    properties.put(ConsumerConfig.GROUP_ID_CONFIG, "hotel-reservation-e2e-" + UUID.randomUUID());
    properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, KafkaAvroDeserializer.class.getName());
    properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
    properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    properties.put("schema.registry.url", "http://localhost:18081");
    this.consumer = new KafkaConsumer<>(properties);
  }

  public static synchronized KafkaEventProbe start() {
    if (activeProbe != null) {
      throw new IllegalStateException("Kafka event probe is already running");
    }

    final KafkaEventProbe probe = new KafkaEventProbe();
    try {
      probe.awaitAssignment();
      activeProbe = probe;
      return probe;
    } catch (final RuntimeException | Error failure) {
      probe.consumer.close();
      throw failure;
    }
  }

  public static synchronized KafkaEventProbe instance() {
    if (activeProbe == null) {
      throw new IllegalStateException("Kafka event probe has not been started");
    }
    return activeProbe;
  }

  public static synchronized void closeActive() {
    if (activeProbe != null) {
      final KafkaEventProbe probe = activeProbe;
      activeProbe = null;
      probe.consumer.close();
    }
  }

  public Map<String, Object> awaitEvent(
      final String topic, final String aggregateId, final String eventType) throws IOException {
    final long deadline = System.nanoTime() + EVENT_TIMEOUT.toNanos();
    while (System.nanoTime() < deadline) {
      final ConsumerRecord<String, GenericRecord> record = this.removePendingEvent(topic, aggregateId, eventType);
      if (record != null) {
        return this.toMap(record);
      }

      final ConsumerRecords<String, GenericRecord> records = this.consumer.poll(Duration.ofMillis(500));
      records.forEach(this.pendingEvents::add);
    }
    throw new AssertionError(
        "Timed out waiting for " + eventType + " on " + topic + " for aggregate " + aggregateId);
  }

  private void awaitAssignment() {
    this.consumer.subscribe(TOPICS);
    final long deadline = System.nanoTime() + ASSIGNMENT_TIMEOUT.toNanos();
    while (System.nanoTime() < deadline) {
      final ConsumerRecords<String, GenericRecord> records = this.consumer.poll(Duration.ofMillis(250));
      records.forEach(this.pendingEvents::add);
      if (!this.consumer.assignment().isEmpty()) {
        return;
      }
    }
    throw new IllegalStateException("Kafka consumer was not assigned partitions for " + TOPICS);
  }

  private ConsumerRecord<String, GenericRecord> removePendingEvent(
      final String topic, final String aggregateId, final String eventType) {
    for (int i = 0; i < this.pendingEvents.size(); i++) {
      final ConsumerRecord<String, GenericRecord> record = this.pendingEvents.get(i);
      if (topic.equals(record.topic())
          && aggregateId.equals(this.value(record.value(), "aggregateId"))
          && eventType.equals(this.value(record.value(), "eventType"))) {
        return this.pendingEvents.remove(i);
      }
    }
    return null;
  }

  private Map<String, Object> toMap(final ConsumerRecord<String, GenericRecord> record) throws IOException {
    final Map<String, Object> event =
        OBJECT_MAPPER.readValue(record.value().toString(), new TypeReference<>() {});
    final Map<String, String> headers = new LinkedHashMap<>();
    for (final Header header : record.headers()) {
      headers.put(header.key(), header.value() == null
          ? null
          : new String(header.value(), StandardCharsets.UTF_8));
    }
    event.put("key", record.key());
    event.put("headers", headers);
    return event;
  }

  private String value(final GenericRecord record, final String field) {
    return String.valueOf(record.get(field));
  }
}
