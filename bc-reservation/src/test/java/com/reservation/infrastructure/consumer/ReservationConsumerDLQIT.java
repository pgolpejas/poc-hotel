package com.reservation.infrastructure.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import com.hotel.event.v1.HotelEvent;
import com.reservation.utils.BaseITTest;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;

class ReservationConsumerDLQIT extends BaseITTest {

  private static final String DLQ_TOPIC = "poc.hotel.v1.dlq.group-reservation-hotel-projection";

  private static final String CONSUMER_ID = "group-reservation-hotel-projection";

  @Autowired
  private StreamBridge streamBridge;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void retriesInvalidEventAndPublishesItToTheConfiguredDlq() {
    final String eventId = UUID.randomUUID().toString();
    final String hotelId = UUID.randomUUID().toString();
    final HotelEvent event = HotelEvent.newBuilder()
        .setEventId(eventId)
        .setEventType("HotelCreated")
        .setAggregateId(hotelId)
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(0)
        .setChanges(List.of())
        .setState(null)
        .build();

    final Properties properties = new Properties();
    properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:19092");
    properties.put(ConsumerConfig.GROUP_ID_CONFIG, "dlq-it-" + UUID.randomUUID());
    properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);

    try (KafkaConsumer<String, byte[]> consumer = new KafkaConsumer<>(properties)) {
      consumer.subscribe(List.of(DLQ_TOPIC));
      consumer.poll(Duration.ofMillis(100));

      assertThat(this.streamBridge.send("hotel-test-out-0",
          MessageBuilder.withPayload(event).setHeader(KafkaHeaders.KEY, hotelId).build())).isTrue();

      final AtomicReference<ConsumerRecord<String, byte[]>> deadLetter = new AtomicReference<>();
      await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
        final var records = consumer.poll(Duration.ofMillis(250));
        if (!records.isEmpty()) {
          deadLetter.set(records.iterator().next());
        }
        assertThat(deadLetter.get()).isNotNull();
      });

      assertThat(deadLetter.get().topic()).isEqualTo(DLQ_TOPIC);
      assertThat(deadLetter.get().value()).isNotEmpty();
    }

    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM inbox_message WHERE consumer_id = ? AND idempotence_id = ?",
        Integer.class, CONSUMER_ID, eventId)).isZero();
  }
}
