package com.hotel.core.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

/**
 * Verifies the JSON conventions applied to both bounded contexts: pretty output
 * and ISO dates (no timestamps). Behaviour-level so it survives upgrades.
 */
class WebConfigurationTest {

  @Nested
  @DisplayName("when building the jackson builder")
  class WhenBuildingJacksonBuilder {

    private final WebConfiguration webConfiguration = new WebConfiguration();

    @Test
    void when_build_expect_dates_not_written_as_timestamps() throws Exception {
      final Jackson2ObjectMapperBuilder builder = this.webConfiguration.jacksonBuilder();
      final var mapper = builder.build();
      assertThat(mapper.getSerializationConfig().isEnabled(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)).isFalse();
      final String json = mapper.writeValueAsString(Map.of("when", LocalDateTime.of(2026, 12, 5, 10, 0)));
      assertThat(json).contains("2026-12-05T10:00").doesNotContain("2026-12-05T09:00:00Z");
    }

    @Test
    void when_build_expect_indent_output_enabled() throws Exception {
      final Jackson2ObjectMapperBuilder builder = this.webConfiguration.jacksonBuilder();
      final var mapper = builder.build();
      final String json = mapper.writeValueAsString(Map.of("key", "value"));
      assertThat(json).contains("\n");
    }
  }
}
