package com.outbox.stream;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.KafkaHeaders;

/**
 * Contract test for the outbox headers map serialization round trip used by
 * {@code OutboxEntityPreProcessor} (writes the headers map as JSON) and
 * {@code OutboxEntityPostProcessorImpl} (reads it back before republishing).
 * Written against behaviour so it survives the Jackson 2 to 3 upgrade.
 */
class HeadersMapRoundTripTest {


  @Nested
  @DisplayName("when serializing and deserializing the kafka headers map")
  class WhenRoundTripHeadersMap {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void when_headers_map_round_trip_expect_keys_and_values_preserved() throws Exception {
      final Map<String, Object> specificHeaders = new HashMap<>();
      final String idempotenceId = UUID.randomUUID().toString();
      final String aggregateKey = "hotel-" + UUID.randomUUID();
      specificHeaders.put("outbox_event_source_id", idempotenceId);
      specificHeaders.put(KafkaHeaders.KEY, aggregateKey);

      final String headersString = this.mapper.writeValueAsString(specificHeaders);
      final Map<String, Object> headersMap = this.mapper.readValue(headersString, new TypeReference<Map<String, Object>>() {
      });

      assertThat(headersMap)
          .containsEntry("outbox_event_source_id", idempotenceId)
          .containsEntry(KafkaHeaders.KEY, aggregateKey);
    }

    @Test
    void when_headers_serialized_expect_valid_json_object() throws Exception {
      final Map<String, Object> specificHeaders = new HashMap<>();
      specificHeaders.put("outbox_event_source_id", UUID.randomUUID().toString());
      final String json = this.mapper.writeValueAsString(specificHeaders);
      assertThat(json).isNotBlank().startsWith("{").endsWith("}");
    }

    @Test
    void when_headers_round_trip_expect_rereserialization_is_stable() throws Exception {
      final Map<String, Object> original = new HashMap<>();
      original.put("event_type", "HotelSnapshot");
      original.put("outbox_event_source_id", UUID.randomUUID().toString());

      final String json = this.mapper.writeValueAsString(original);
      final Map<String, Object> restored = this.mapper.readValue(json, new TypeReference<Map<String, Object>>() {
      });
      final String jsonAgain = this.mapper.writeValueAsString(restored);

      assertThat(jsonAgain).isEqualTo(json);
    }
  }
}
