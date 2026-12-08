package com.reservation.infrastructure.consumer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.time.Instant;

import com.hotel.core.domain.utils.EventHelper;
import com.hotel.event.v1.HotelEvent;
import com.hotel.event.v1.HotelState;
import com.reservation.utils.BaseITTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.jdbc.Sql;

/**
 * E2E Kafka consumer IT: publishes a real Avro HotelEvent into
 * poc.hotel.v1 through Kafka (Schema Registry, RecordNameStrategy) and
 * verifies the whole chain: broker -> binder deserialization -> routing ->
 * HotelDataConsumer -> redis projection.
 *
 * Requires the `it` docker-compose stack with the HotelEvent schema registered.
 */
@Sql(executionPhase = org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_METHOD,
    scripts = "/sql/truncate.sql")
class HotelDataConsumerKafkaIT extends BaseITTest {

  private static final UUID HOTEL_ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");
  @Autowired
  private com.reservation.infrastructure.repository.redis.HotelRedisRepository hotelRedisRepository;

  @Autowired
  private StreamBridge streamBridge;

  private static HotelEvent hotelEvent() {
    return HotelEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType("HotelCreated")
        .setAggregateId(HOTEL_ID.toString())
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(7)
        .setState(HotelState.newBuilder()
        .setId(HOTEL_ID.toString())
        .setName("Kafka E2E Hotel")
        .setAddress("Kafka Street 1")
        .setCity("Kafka City")
        .setCountry("Kafka Country")
        .setPostalCode("KCP1")
        .setState("Active")
        .build())
        .build();
  }

  @Test
  @DisplayName("when a HotelEvent is published to Kafka then the redis projection is updated")
  void when_hotel_event_published_then_redis_updated() {
    // idempotency: remove any hotel entity left by other suites sharing this UUID
    this.hotelRedisRepository.deleteById(HOTEL_ID);

    final HotelEvent event = hotelEvent();

    final Map<String, Object> headers = new HashMap<>();
    headers.put(EventHelper.EVENT_TYPE, "HotelCreated");
    headers.put(KafkaHeaders.KEY, HOTEL_ID.toString());
    this.streamBridge.send("hotel-test-out-0",
        MessageBuilder.withPayload((Object) event).copyHeaders(headers).build());

    org.awaitility.Awaitility.await()
        .atMost(java.time.Duration.ofSeconds(20))
        .until(() -> this.hotelRedisRepository.findById(HOTEL_ID).isPresent());

    final var hotel = this.hotelRedisRepository.findById(HOTEL_ID).orElseThrow();
    org.assertj.core.api.Assertions.assertThat(hotel.getName()).isEqualTo("Kafka E2E Hotel");
    org.assertj.core.api.Assertions.assertThat(hotel.getAddress()).isEqualTo("Kafka Street 1");
  }
}
