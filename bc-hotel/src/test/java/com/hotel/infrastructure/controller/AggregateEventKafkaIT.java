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
import com.hotel.utils.MasterDataFixtures;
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
import org.springframework.jdbc.core.JdbcTemplate;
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

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void hotel_create_publishes_complete_event_to_kafka() {
    final UUID hotelId = UUID.randomUUID();
    try (KafkaConsumer<String, HotelEvent> consumer = this.subscribe(HOTEL_TOPIC)) {
      this.createHotel(hotelId);

      final ConsumerRecord<String, HotelEvent> createdRecord = this.awaitEvent(consumer,
          event -> hotelId.toString().contentEquals(event.getAggregateId())
              && "HotelCreated".contentEquals(event.getEventType()));
      final HotelEvent created = createdRecord.value();
      this.assertHotelEnvelope(created, hotelId.toString(), "HotelCreated", 0);
      assertKafkaHeaders(createdRecord, created.getEventId().toString(), "HotelCreated", "Hotel",
          hotelId.toString(), created.getOccurredOn());
      assertThat(created.getChanges()).isEmpty();
      assertThat(created.getTraits()).isEmpty();
      assertThat(created.getState().getId()).hasToString(hotelId.toString());
      assertThat(created.getState().getName()).hasToString("Hotel Original");
      assertThat(created.getState().getAddress()).hasToString("Street 1");
      assertThat(created.getState().getCity()).hasToString("Madrid");
      assertThat(created.getState().getState()).hasToString("MD");
      assertThat(created.getState().getCountry()).hasToString("ES");
      assertThat(created.getState().getPostalCode()).hasToString("28001");
    }
  }

  @Test
  void hotel_update_publishes_complete_event_to_kafka() {
    final UUID hotelId = UUID.randomUUID();
    this.createHotel(hotelId);
    try (KafkaConsumer<String, HotelEvent> consumer = this.subscribe(HOTEL_TOPIC)) {
      final ResponseEntity<HotelDto> updateResponse = this.restTemplate.exchange(
          HOTEL_PATH, HttpMethod.PUT, RequestUtils.buildRequest(null, hotelDto(hotelId, "Hotel Updated",
              "Street 2", "Barcelona", "CT", "08001")), HotelDto.class);
      assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
      this.publishOnePendingEvent();
      final ConsumerRecord<String, HotelEvent> updateRecord = this.awaitEvent(consumer,
          event -> hotelId.toString().contentEquals(event.getAggregateId())
              && "HotelUpdated".contentEquals(event.getEventType()));
      final HotelEvent updated = updateRecord.value();
      this.assertHotelEnvelope(updated, hotelId.toString(), "HotelUpdated", 1);
      assertKafkaHeaders(updateRecord, updated.getEventId().toString(), "HotelUpdated", "Hotel",
          hotelId.toString(), updated.getOccurredOn());
      assertThat(updated.getChanges()).hasSize(5);
      assertThat(this.hotelChanges(updated)).containsExactlyInAnyOrderEntriesOf(Map.of(
          "name", "Hotel Original -> Hotel Updated",
          "address", "Street 1 -> Street 2",
          "city", "Madrid -> Barcelona",
          "state", "MD -> CT",
          "postalCode", "28001 -> 08001"));
      assertThat(updated.getTraits()).isEmpty();
      assertThat(updated.getState().getId()).hasToString(hotelId.toString());
      assertThat(updated.getState().getName()).hasToString("Hotel Updated");
      assertThat(updated.getState().getAddress()).hasToString("Street 2");
      assertThat(updated.getState().getCity()).hasToString("Barcelona");
      assertThat(updated.getState().getState()).hasToString("CT");
      assertThat(updated.getState().getCountry()).hasToString("ES");
      assertThat(updated.getState().getPostalCode()).hasToString("08001");
    }
  }

  @Test
  void hotel_delete_publishes_complete_event_to_kafka() {
    final UUID hotelId = UUID.randomUUID();
    this.createHotel(hotelId);
    this.updateHotel(hotelId);
    try (KafkaConsumer<String, HotelEvent> consumer = this.subscribe(HOTEL_TOPIC)) {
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
      assertThat(deleted.getTraits()).isEmpty();
      assertThat(deleted.getState()).isNull();
    }
  }

  @Test
  @Sql("/sql/hotel/single.sql")
  void room_create_publishes_complete_event_to_kafka() {
    final UUID roomId = UUID.randomUUID();
    try (KafkaConsumer<String, RoomEvent> consumer = this.subscribe(ROOM_TOPIC)) {
      this.createRoom(roomId);

      final ConsumerRecord<String, RoomEvent> createdRecord = this.awaitEvent(consumer,
          event -> roomId.toString().contentEquals(event.getAggregateId())
              && "RoomCreated".contentEquals(event.getEventType()));
      final RoomEvent created = createdRecord.value();
      this.assertRoomEnvelope(created, roomId.toString(), "RoomCreated", 0);
      assertKafkaHeaders(createdRecord, created.getEventId().toString(), "RoomCreated", "Room",
          roomId.toString(), created.getOccurredOn());
      assertThat(created.getChanges()).isEmpty();
      assertThat(created.getTraits()).isEmpty();
      assertThat(created.getState().getId()).hasToString(roomId.toString());
      assertThat(created.getState().getRoomTypeId()).isEqualTo(1);
      assertThat(created.getState().getHotelId()).hasToString(HOTEL_ID.toString());
      assertThat(created.getState().getName()).hasToString("Room A");
      assertThat(created.getState().getFloor()).isEqualTo(1);
      assertThat(created.getState().getRoomNumber()).hasToString("101");
      assertThat(created.getState().getAvailable()).isTrue();
    }
  }

  @Test
  @Sql("/sql/hotel/single.sql")
  void room_update_publishes_complete_event_to_kafka() {
    final UUID roomId = UUID.randomUUID();
    this.createRoom(roomId);
    try (KafkaConsumer<String, RoomEvent> consumer = this.subscribe(ROOM_TOPIC)) {
      final ResponseEntity<RoomDto> updateResponse = this.restTemplate.exchange(
          ROOM_PATH, HttpMethod.PUT, RequestUtils.buildRequest(null, roomDto(roomId, "Room B", 2, "102", false)),
          RoomDto.class);
      assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
      this.publishOnePendingEvent();

      final ConsumerRecord<String, RoomEvent> updateRecord = this.awaitEvent(consumer,
          event -> roomId.toString().contentEquals(event.getAggregateId())
              && "RoomUpdated".contentEquals(event.getEventType()));
      final RoomEvent updated = updateRecord.value();
      this.assertRoomEnvelope(updated, roomId.toString(), "RoomUpdated", 1);
      assertKafkaHeaders(updateRecord, updated.getEventId().toString(), "RoomUpdated", "Room",
          roomId.toString(), updated.getOccurredOn());
      assertThat(updated.getChanges()).hasSize(4);
      assertThat(this.roomChanges(updated)).containsExactlyInAnyOrderEntriesOf(Map.of(
          "name", "Room A -> Room B",
          "floor", "1 -> 2",
          "roomNumber", "101 -> 102",
          "available", "true -> false"));
      assertThat(updated.getTraits()).isEmpty();
      assertThat(updated.getState().getId()).hasToString(roomId.toString());
      assertThat(updated.getState().getRoomTypeId()).isEqualTo(1);
      assertThat(updated.getState().getHotelId()).hasToString(HOTEL_ID.toString());
      assertThat(updated.getState().getName()).hasToString("Room B");
      assertThat(updated.getState().getFloor()).isEqualTo(2);
      assertThat(updated.getState().getRoomNumber()).hasToString("102");
      assertThat(updated.getState().getAvailable()).isFalse();
    }
  }

  @Test
  @Sql("/sql/hotel/single.sql")
  void room_delete_publishes_complete_event_to_kafka() {
    final UUID roomId = UUID.randomUUID();
    this.createRoom(roomId);
    this.updateRoom(roomId);
    try (KafkaConsumer<String, RoomEvent> consumer = this.subscribe(ROOM_TOPIC)) {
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

  private void createHotel(final UUID hotelId) {
    MasterDataFixtures.seed(this.jdbcTemplate);
    final ResponseEntity<HotelDto> response = this.restTemplate.exchange(
        HOTEL_PATH, HttpMethod.POST, RequestUtils.buildRequest(null,
            hotelDto(hotelId, "Hotel Original", "Street 1", "Madrid", "MD", "28001")),
        HotelDto.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    this.publishOnePendingEvent();
  }

  private void updateHotel(final UUID hotelId) {
    final ResponseEntity<HotelDto> response = this.restTemplate.exchange(
        HOTEL_PATH, HttpMethod.PUT, RequestUtils.buildRequest(null,
            hotelDto(hotelId, "Hotel Updated", "Street 2", "Barcelona", "CT", "08001")),
        HotelDto.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    this.publishOnePendingEvent();
  }

  private void createRoom(final UUID roomId) {
    final ResponseEntity<RoomDto> response = this.restTemplate.exchange(
        ROOM_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, roomDto(roomId, "Room A", 1, "101", true)),
        RoomDto.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    this.publishOnePendingEvent();
  }

  private void updateRoom(final UUID roomId) {
    final ResponseEntity<RoomDto> response = this.restTemplate.exchange(
        ROOM_PATH, HttpMethod.PUT, RequestUtils.buildRequest(null, roomDto(roomId, "Room B", 2, "102", false)),
        RoomDto.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    this.publishOnePendingEvent();
  }

  private static HotelDto hotelDto(
      final UUID hotelId, final String name, final String address, final String city,
      final String state, final String postalCode) {
    return new HotelDto()
        .id(hotelId)
        .name(name)
        .address(address)
        .city(city)
        .state(state)
        .country("ES")
        .postalCode(postalCode);
  }

  private static RoomDto roomDto(
      final UUID roomId, final String name, final Integer floor, final String roomNumber,
      final boolean available) {
    return new RoomDto()
        .id(roomId)
        .hotelId(HOTEL_ID)
        .roomTypeId(1)
        .name(name)
        .floor(floor)
        .roomNumber(roomNumber)
        .available(available);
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
      for (final ConsumerRecord<String, T> consumerRecord : consumer.poll(Duration.ofMillis(250))) {
        if (matches.test(consumerRecord.value())) {
          return consumerRecord;
        }
      }
    }
    throw new AssertionError("Timed out waiting for the expected Kafka event");
  }

  private static void assertHotelEnvelope(
      final HotelEvent event, final String aggregateId, final String eventType, final int version) {
    assertThat(event.getEventId()).isNotNull();
    assertThat(event.getEventType()).hasToString(eventType);
    assertThat(event.getAggregateId()).hasToString(aggregateId);
    assertThat(event.getOccurredOn()).isNotNull();
    assertThat(event.getTriggeredBy()).hasToString("system");
    assertThat(event.getVersion()).isEqualTo(version);
  }

  private static void assertRoomEnvelope(
      final RoomEvent event, final String aggregateId, final String eventType, final int version) {
    assertThat(event.getEventId()).isNotNull();
    assertThat(event.getEventType()).hasToString(eventType);
    assertThat(event.getAggregateId()).hasToString(aggregateId);
    assertThat(event.getOccurredOn()).isNotNull();
    assertThat(event.getTriggeredBy()).hasToString("system");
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
      return Map.of();
    }
    final Map<String, String> result = new HashMap<>();
    values.forEach((key, value) -> result.put(key.toString(), value.toString()));
    return result;
  }

  private static String header(final ConsumerRecord<String, ?> consumerRecord, final String name) {
    final Header header = consumerRecord.headers().lastHeader(name);
    assertThat(header).as("Kafka header %s", name).isNotNull();
    return new String(header.value(), StandardCharsets.UTF_8);
  }

  private static void assertKafkaHeaders(
      final ConsumerRecord<String, ?> consumerRecord, final String eventId, final String eventType,
      final String entityType, final String aggregateId, final Instant occurredOn) {
    assertThat(consumerRecord.key()).isEqualTo(aggregateId);
    assertThat(header(consumerRecord, "event_id")).isEqualTo(eventId);
    assertThat(header(consumerRecord, "event_type")).isEqualTo(eventType);
    assertThat(header(consumerRecord, "entity_type")).isEqualTo(entityType);
    assertThat(header(consumerRecord, "occurred_on")).isEqualTo(DateTimeFormatter.ISO_INSTANT.format(occurredOn));
    assertThat(header(consumerRecord, "schema_version")).isEqualTo("1");
  }
}
