package com.hotel.infrastructure.serialization;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.utils.BaseITTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Verifies the JSON date serialization convention of the context (BC-Hotel):
 * ISO-8601 strings, never numeric timestamps. Written against behaviour so it
 * detects regressions during the Jackson 2 to Jackson 3 upgrade.
 */
class JacksonDateSerializationIT extends BaseITTest {

  private static final LocalDateTime WHEN = LocalDateTime.of(2026, 12, 5, 10, 0);

  @Nested
  @DisplayName("when serializing a LocalDateTime with the context mapper")
  class WhenSerializingLocalDateTime {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void when_serialize_expect_iso_string_not_timestamp() throws Exception {
      final String json = this.objectMapper.writeValueAsString(Map.of("when", WHEN));
      final JsonNode node = this.objectMapper.readTree(json);

      assertThat(node.get("when").isTextual()).isTrue();
      assertThat(node.get("when").asText()).isEqualTo("2026-12-05T10:00:00");
    }

    @Test
    void when_serialize_expect_no_epoch_timestamps() throws Exception {
      final String json = this.objectMapper.writeValueAsString(Map.of("when", WHEN));
      assertThat(json).doesNotContain("2026-12-05T09:00:00Z").doesNotContain(":1764");
    }
  }
}
