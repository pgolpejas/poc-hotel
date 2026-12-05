package com.outbox.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Verifies the conditionally registered ObjectMapper of the outbox starter.
 * Contract written against behaviour (ISO dates, no timestamps) so it stays
 * valid through the Jackson 2 to 3 upgrade.
 */
class ObjectMapperAutoConfigurationTest {

  private ApplicationContextRunner runner() {
    return new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, ObjectMapperAutoConfiguration.class));
  }

  @Nested
  @DisplayName("when outbox.create-object-mapper-if-missed=true")
  class WhenPropertyEnabled {

    @Test
    void when_property_enabled_expect_object_mapper_bean_registered() {
      runner().withPropertyValues("outbox.create-object-mapper-if-missed=true")
          .run(context -> assertThat(context).hasSingleBean(com.fasterxml.jackson.databind.ObjectMapper.class));
    }

    @Test
    void when_property_enabled_and_user_mapper_exists_expect_user_mapper_wins() {
      runner().withPropertyValues("outbox.create-object-mapper-if-missed=true")
          .withBean("userMapper", com.fasterxml.jackson.databind.ObjectMapper.class,
              com.fasterxml.jackson.databind.ObjectMapper::new)
          .run(context -> {
            assertThat(context).hasSingleBean(com.fasterxml.jackson.databind.ObjectMapper.class);
            // @ConditionalOnMissingBean must prefer the user-provided bean
            assertThat(context.getBean(com.fasterxml.jackson.databind.ObjectMapper.class))
                .isSameAs(context.getBean("userMapper"));
          });
    }

    @Test
    void when_property_enabled_expect_dates_serialized_as_iso_not_timestamps() {
      runner().withPropertyValues("outbox.create-object-mapper-if-missed=true")
          .run(context -> {
            final var mapper = context.getBean(com.fasterxml.jackson.databind.ObjectMapper.class);
            final com.fasterxml.jackson.databind.JsonNode node = mapper.readTree(
                mapper.writeValueAsString(java.util.Map.of("when", LocalDateTime.of(2026, 12, 5, 10, 0))));
            assertThat(node.get("when").isTextual()).isTrue();
            assertThat(node.get("when").asText()).contains("2026-12-05T10:00");
          });
    }
  }

  @Nested
  @DisplayName("when outbox.create-object-mapper-if-missed missing")
  class WhenPropertyMissing {

    @Test
    void when_property_missing_expect_no_object_mapper_from_outbox() {
      runner().run(context -> {
        // JacksonAutoConfiguration does not register an ObjectMapper bean in a runner
        assertThat(context).doesNotHaveBean("objectMapper");
        assertThat(context).doesNotHaveBean(com.outbox.configuration.ObjectMapperAutoConfiguration.class + "#objectMapper");
      });
    }
  }
}
