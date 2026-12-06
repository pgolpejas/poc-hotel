package com.hotel.core.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Verifies the JSON conventions applied to both bounded contexts: ISO date
 * times (Jackson 3 default) and pretty output through the shared builder.
 */
class WebConfigurationTest {

  @Test
  @DisplayName("when building the shared mapper expect ISO date times and indented output")
  void when_build_expect_iso_dates_and_pretty_output() throws Exception {
    final JsonMapper.Builder builder = new WebConfiguration().jacksonBuilder();
    final ObjectMapper mapper = builder.build();

    final String json = mapper.writeValueAsString(Map.of("when", LocalDateTime.of(2026, 12, 5, 10, 0)));

    assertThat(json).contains("2026-12-05T10:00")
        .doesNotContain("2026-12-05T09:00:00Z")
        .contains("\n");
  }
}
