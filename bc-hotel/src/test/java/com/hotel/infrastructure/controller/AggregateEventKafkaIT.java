package com.hotel.infrastructure.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.hotel.event.v1.HotelEvent;
import com.hotel.openapi.model.HotelDto;
import com.hotel.openapi.model.RoomDto;
import com.hotel.utils.BaseITTest;
import com.hotel.utils.RequestUtils;
import com.room.event.v1.RoomEvent;
import dev.inditex.scsoutbox.publish.OutboxPublishingTask;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.jdbc.Sql;

@AutoConfigureTestRestTemplate
class AggregateEventKafkaIT extends BaseITTest {

  private static final String HOTEL_PATH = "/v1/hotel";
  private static final String ROOM_PATH = "/v1/hotel-room";
  private static final String HOTEL_TOPIC = "poc.hotel.v1";
  private static final String ROOM_TOPIC = "poc.room.v1";
  private static final UUID HOTEL_ID = UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828");
  private static final Duration EVENT_TIMEOUT = Duration.ofSeconds(20);

  @Autowired
  private TestRestTemplate restTemplate;

  @Autowired
  private OutboxPublishingTask outboxPublishingTask;

  @Test
  void hotel_crud_publishes_complete_events_to_kafka() {
    final UUID hotelId = UUID.randomUUID();
    try (KafkaConsumer<String, HotelEvent> consumer = this.subscribe(HOTEL_TOPIC)) {
      final HotelDto createdHotel = new HotelDto()
          .id(hotelId)
          .name("Hotel Original")
          .address("Street 1")
          .city("Madrid")
          .state("MD")
          .country("ES")
          .postalCode("28001");

      final ResponseEntity<HotelDto> createResponse = this.restTemplate.exchange(
          HOTEL_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, createdHotel), HotelDto.class);
      assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, HotelEvent> createdRecord = this.awaitEvent(consumer,
          event -> hotelId.toString().contentEquals(event.getAggregateId())
              && "HotelCreated".contentEquals(event.getEventType()));
      final HotelEvent created = createdRecord.value();
      this.assertHotelEnvelope(created, hotelId.toString(), "HotelCreated", 0);
      assertKafkaHeaders(createdRecord, created.getEventId().toString(), "HotelCreated", "Hotel",
          hotelId.toString(), created.getOccurredOn());
      assertThat(created.getChanges()).isEmpty();
      assertThat(created.getTraits()).isNull();
      assertThat(created.getState().getId().toString()).isEqualTo(hotelId.toString());
      assertThat(created.getState().getName().toString()).isEqualTo("Hotel Original");
      assertThat(created.getState().getAddress().toString()).isEqualTo("Street 1");
      assertThat(created.getState().getCity().toString()).isEqualTo("Madrid");
      assertThat(created.getState().getState().toString()).isEqualTo("MD");
      assertThat(created.getState().getCountry().toString()).isEqualTo("ES");
      assertThat(created.getState().getPostalCode().toString()).isEqualTo("28001");

      final HotelDto updatedHotel = new HotelDto()
          .id(hotelId)
          .name("Hotel Updated")
          .address("Street 2")
          .city("Barcelona")
          .state("CT")
          .country("ES")
          .postalCode("08001");
      final ResponseEntity<HotelDto> updateResponse = this.restTemplate.exchange(
          HOTEL_PATH, HttpMethod.PUT, RequestUtils.buildRequest(null, updatedHotel), HotelDto.class);
      assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, HotelEvent> updatedRecord = this.awaitEvent(consumer,
          event -> hotelId.toString().contentEquals(event.getAggregateId())
              && "HotelUpdated".contentEquals(event.getEventType()));
      final HotelEvent updated = updatedRecord.value();
      this.assertHotelEnvelope(updated, hotelId.toString(), "HotelUpdated", 1);
      assertKafkaHeaders(updatedRecord, updated.getEventId().toString(), "HotelUpdated", "Hotel",
          hotelId.toString(), updated.getOccurredOn());
      assertThat(updated.getChanges()).hasSize(5);
      assertThat(this.hotelChanges(updated)).containsExactlyInAnyOrderEntriesOf(Map.of(
          "name", "Hotel Original -> Hotel Updated",
          "address", "Street 1 -> Street 2",
          "city", "Madrid -> Barcelona",
          "state", "MD -> CT",
          "postalCode", "28001 -> 08001"));
      assertThat(updated.getTraits()).isNull();
      assertThat(updated.getState().getId().toString()).isEqualTo(hotelId.toString());
      assertThat(updated.getState().getName().toString()).isEqualTo("Hotel Updated");
      assertThat(updated.getState().getAddress().toString()).isEqualTo("Street 2");
      assertThat(updated.getState().getCity().toString()).isEqualTo("Barcelona");
      assertThat(updated.getState().getState().toString()).isEqualTo("CT");
      assertThat(updated.getState().getCountry().toString()).isEqualTo("ES");
      assertThat(updated.getState().getPostalCode().toString()).isEqualTo("08001");

      final ResponseEntity<Void> deleteResponse = this.restTemplate.exchange(
          HOTEL_PATH + "/{id}", HttpMethod.DELETE, RequestUtils.buildRequest(null, null), Void.class, hotelId);
      assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, HotelEvent> deletedRecord = this.awaitEvent(consumer,
          event -> hotelId.toString().contentEquals(event.getAggregateId())
              && "HotelDeleted".contentEquals(event.getEventType()));
      final HotelEvent deleted = deletedRecord.value();
      this.assertHotelEnvelope(deleted, hotelId.toString(), "HotelDeleted", 2);
      assertKafkaHeaders(deletedRecord, deleted.getEventId().toString(), "HotelDeleted", "Hotel",
          hotelId.toString(), deleted.getOccurredOn());
      assertThat(deleted.getChanges()).isEmpty();
      assertThat(deleted.getTraits()).isNull();
      assertThat(deleted.getState()).isNull();
    }
  }

  @Test
  @Sql("/sql/hotel/single.sql")
  void room_crud_publishes_complete_events_to_kafka() {
    final UUID roomId = UUID.randomUUID();
    try (KafkaConsumer<String, RoomEvent> consumer = this.subscribe(ROOM_TOPIC)) {
      final RoomDto createdRoom = new RoomDto()
          .id(roomId)
          .hotelId(HOTEL_ID)
          .roomTypeId(1)
          .name("Room A")
          .floor(1)
          .roomNumber("101")
          .available(true);

      final ResponseEntity<RoomDto> createResponse = this.restTemplate.exchange(
          ROOM_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, createdRoom), RoomDto.class);
      assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, RoomEvent> createdRecord = this.awaitEvent(consumer,
          event -> roomId.toString().contentEquals(event.getAggregateId())
              && "RoomCreated".contentEquals(event.getEventType()));
      final RoomEvent created = createdRecord.value();
      this.assertRoomEnvelope(created, roomId.toString(), "RoomCreated", 0);
      assertKafkaHeaders(createdRecord, created.getEventId().toString(), "RoomCreated", "Room",
          roomId.toString(), created.getOccurredOn());
      assertThat(created.getChanges()).isEmpty();
      assertThat(created.getTraits()).isNull();
      assertThat(created.getState().getId().toString()).isEqualTo(roomId.toString());
      assertThat(created.getState().getRoomTypeId()).isEqualTo(1);
      assertThat(created.getState().getHotelId().toString()).isEqualTo(HOTEL_ID.toString());
      assertThat(created.getState().getName().toString()).isEqualTo("Room A");
      assertThat(created.getState().getFloor()).isEqualTo(1);
      assertThat(created.getState().getRoomNumber().toString()).isEqualTo("101");
      assertThat(created.getState().getAvailable()).isTrue();

      final RoomDto updatedRoom = new RoomDto()
          .id(roomId)
          .hotelId(HOTEL_ID)
          .roomTypeId(1)
          .name("Room B")
          .floor(2)
          .roomNumber("102")
          .available(false);
      final ResponseEntity<RoomDto> updateResponse = this.restTemplate.exchange(
          ROOM_PATH, HttpMethod.PUT, RequestUtils.buildRequest(null, updatedRoom), RoomDto.class);
      assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, RoomEvent> updatedRecord = this.awaitEvent(consumer,
          event -> roomId.toString().contentEquals(event.getAggregateId())
              && "RoomUpdated".contentEquals(event.getEventType()));
      final RoomEvent updated = updatedRecord.value();
      this.assertRoomEnvelope(updated, roomId.toString(), "RoomUpdated", 1);
      assertKafkaHeaders(updatedRecord, updated.getEventId().toString(), "RoomUpdated", "Room",
          roomId.toString(), updated.getOccurredOn());
      assertThat(updated.getChanges()).hasSize(4);
      assertThat(this.roomChanges(updated)).containsExactlyInAnyOrderEntriesOf(Map.of(
          "name", "Room A -> Room B",
          "floor", "1 -> 2",
          "roomNumber", "101 -> 102",
          "available", "true -> false"));
      assertThat(updated.getTraits()).isNull();
      assertThat(updated.getState().getId().toString()).isEqualTo(roomId.toString());
      assertThat(updated.getState().getRoomTypeId()).isEqualTo(1);
      assertThat(updated.getState().getHotelId().toString()).isEqualTo(HOTEL_ID.toString());
      assertThat(updated.getState().getName().toString()).isEqualTo("Room B");
      assertThat(updated.getState().getFloor()).isEqualTo(2);
      assertThat(updated.getState().getRoomNumber().toString()).isEqualTo("102");
      assertThat(updated.getState().getAvailable()).isFalse();

      final ResponseEntity<Void> deleteResponse = this.restTemplate.exchange(
          ROOM_PATH + "/{id}", HttpMethod.DELETE, RequestUtils.buildRequest(null, null), Void.class, roomId);
      assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, RoomEvent> deletedRecord = this.awaitEvent(consumer,
          event -> roomId.toString().contentEquals(event.getAggregateId())
              && "RoomDeleted".contentEquals(event.getEventType()));
      final RoomEvent deleted = deletedRecord.value();
      this.assertRoomEnvelope(deleted, roomId.toString(), "RoomDeleted", 2);
      assertKafkaHeaders(deletedRecord, deleted.getEventId().toString(), "RoomDeleted", "Room",
          roomId.toString(), deleted.getOccurredOn());
      assertThat(deleted.getChanges()).isEmpty();
      assertThat(this.stringMap(deleted.getTraits()))
          .isEqualTo(Map.of("hotelId", HOTEL_ID.toString()));
      assertThat(deleted.getState()).isNull();
    }
  }

  private void publishOnePendingEvent() {
    assertThat(this.outboxPublishingTask.run().getNumOfPublishedMessages()).isEqualTo(1);
  }

  private static <T> KafkaConsumer<String, T> subscribe(final String topic) {
    final Properties properties = new Properties();
    properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:19092");
    properties.put(ConsumerConfig.GROUP_ID_CONFIG, "aggregate-event-it-" + UUID.randomUUID());
    properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, KafkaAvroDeserializer.class.getName());
    properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
    properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    properties.put("schema.registry.url", "http://localhost:8081");
    properties.put("specific.avro.reader", true);

    final KafkaConsumer<String, T> consumer = new KafkaConsumer<>(properties);
    consumer.subscribe(List.of(topic));
    final long deadline = System.nanoTime() + EVENT_TIMEOUT.toNanos();
    while (consumer.assignment().isEmpty() && System.nanoTime() < deadline) {
      consumer.poll(Duration.ofMillis(100));
    }
    assertThat(consumer.assignment()).as("Kafka topic partition assignment").isNotEmpty();
    return consumer;
  }

  private static <T> ConsumerRecord<String, T> awaitEvent(
      final KafkaConsumer<String, T> consumer, final Predicate<T> matches) {
    final long deadline = System.nanoTime() + EVENT_TIMEOUT.toNanos();
    while (System.nanoTime() < deadline) {
      for (final ConsumerRecord<String, T> record : consumer.poll(Duration.ofMillis(250))) {
        if (matches.test(record.value())) {
          return record;
        }
      }
    }
    throw new AssertionError("Timed out waiting for the expected Kafka event");
  }

  private static void assertHotelEnvelope(
      final HotelEvent event, final String aggregateId, final String eventType, final int version) {
    assertThat(event.getEventId()).isNotNull();
    assertThat(event.getEventType().toString()).isEqualTo(eventType);
    assertThat(event.getAggregateId().toString()).isEqualTo(aggregateId);
    assertThat(event.getOccurredOn()).isNotNull();
    assertThat(event.getTriggeredBy().toString()).isEqualTo("system");
    assertThat(event.getVersion()).isEqualTo(version);
  }

  private static void assertRoomEnvelope(
      final RoomEvent event, final String aggregateId, final String eventType, final int version) {
    assertThat(event.getEventId()).isNotNull();
    assertThat(event.getEventType().toString()).isEqualTo(eventType);
    assertThat(event.getAggregateId().toString()).isEqualTo(aggregateId);
    assertThat(event.getOccurredOn()).isNotNull();
    assertThat(event.getTriggeredBy().toString()).isEqualTo("system");
    assertThat(event.getVersion()).isEqualTo(version);
  }

  private static Map<String, String> hotelChanges(final HotelEvent event) {
    return event.getChanges().stream().collect(Collectors.toMap(
        change -> change.getField().toString(),
        change -> change(change.getOldValue(), change.getNewValue())));
  }

  private static Map<String, String> roomChanges(final RoomEvent event) {
    return event.getChanges().stream().collect(Collectors.toMap(
        change -> change.getField().toString(),
        change -> change(change.getOldValue(), change.getNewValue())));
  }

  private static String change(final CharSequence oldValue, final CharSequence newValue) {
    return String.valueOf(oldValue) + " -> " + String.valueOf(newValue);
  }

  private static Map<String, String> stringMap(final Map<CharSequence, CharSequence> values) {
    if (values == null) {
      return null;
    }
    final Map<String, String> result = new HashMap<>();
    values.forEach((key, value) -> result.put(key.toString(), value.toString()));
    return result;
  }

  private static String header(final ConsumerRecord<String, ?> record, final String name) {
    final Header header = record.headers().lastHeader(name);
    assertThat(header).as("Kafka header %s", name).isNotNull();
    return new String(header.value(), StandardCharsets.UTF_8);
  }

  private static void assertKafkaHeaders(
      final ConsumerRecord<String, ?> record, final String eventId, final String eventType,
      final String entityType, final String aggregateId, final Instant occurredOn) {
    assertThat(record.key()).isEqualTo(aggregateId);
    assertThat(header(record, "event_id")).isEqualTo(eventId);
    assertThat(header(record, "event_type")).isEqualTo(eventType);
    assertThat(header(record, "entity_type")).isEqualTo(entityType);
    assertThat(header(record, "occurred_on")).isEqualTo(DateTimeFormatter.ISO_INSTANT.format(occurredOn));
    assertThat(header(record, "schema_version")).isEqualTo("1");
  }
}
