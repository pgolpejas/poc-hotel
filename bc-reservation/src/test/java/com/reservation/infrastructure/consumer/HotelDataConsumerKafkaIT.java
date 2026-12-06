package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

import java.util.UUID;

import java.util.HashMap;
import java.util.Map;

import com.hotel.domain.avro.v1.HotelSnapshot;
import com.hotel.core.domain.utils.EventHelper;
import com.reservation.utils.BaseITTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.jdbc.Sql;

/**
 * E2E Kafka consumer IT: publishes a real Avro HotelSnapshot into
 * poc.hotel.data.v1 through Kafka (Schema Registry, RecordNameStrategy) and
 * verifies the whole chain: broker -> binder deserialization -> routing ->
 * HotelDataConsumer -> redis projection.
 *
 * Requires the `it` docker-compose stack (schema registry auto-imports the
 * hotel_snapshot.avsc subject).
 */
@Sql(executionPhase = org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_METHOD,
    scripts = "/sql/truncate.sql")
class HotelDataConsumerKafkaIT extends BaseITTest {

  private static final UUID HOTEL_ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");
  private static final String TOPIC = "poc.hotel.data.v1";
  private static final String EVENT_TYPE = "Hotel";

  @Autowired
  private com.reservation.infrastructure.repository.redis.HotelRedisRepository hotelRedisRepository;

  @Autowired
  private StreamBridge streamBridge;

  private static HotelSnapshot hotelSnapshot() {
    return HotelSnapshot.newBuilder()
        .setVersion(7)
        .setId(HOTEL_ID)
        .setName("Kafka E2E Hotel")
        .setAddress("Kafka Street 1")
        .setCity("Kafka City")
        .setCountry("Kafka Country")
        .setPostalCode("KCP1")
        .setState("Active")
        .build();
  }

  @Test
  @DisplayName("when a HotelSnapshot is published to Kafka then the redis projection is updated")
  void when_hotel_snapshot_published_then_redis_updated() {
    // idempotency: remove any hotel entity left by other suites sharing this UUID
    this.hotelRedisRepository.deleteById(HOTEL_ID);

    final HotelSnapshot snapshot = hotelSnapshot();

    final Map<String, Object> headers = new HashMap<>();
    headers.put(EventHelper.EVENT_TYPE, EVENT_TYPE);
    this.streamBridge.send("hotel-data-test-out-0",
        MessageBuilder.withPayload((Object) snapshot).copyHeaders(headers).build());

    org.awaitility.Awaitility.await()
        .atMost(java.time.Duration.ofSeconds(20))
        .until(() -> this.hotelRedisRepository.findById(HOTEL_ID).isPresent());

    final var hotel = this.hotelRedisRepository.findById(HOTEL_ID).orElseThrow();
    org.assertj.core.api.Assertions.assertThat(hotel.getName()).isEqualTo("Kafka E2E Hotel");
    org.assertj.core.api.Assertions.assertThat(hotel.getAddress()).isEqualTo("Kafka Street 1");
  }
}
