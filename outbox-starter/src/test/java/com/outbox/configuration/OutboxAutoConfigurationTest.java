package com.outbox.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.outbox.stream.OutboxPublisherTask;
import com.outbox.stream.postprocessors.OutboxEntityPostProcessor;
import com.outbox.stream.postprocessors.OutboxEntityPostProcessorImpl;
import com.outbox.stream.preprocessors.OutboxDomainEntityPreProcessorImpl;
import com.outbox.stream.preprocessors.OutboxSnapshotEntityPreProcessorImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.stream.config.BindingServiceProperties;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Verifies the auto-configuration contract of the transactional outbox starter.
 */
class OutboxAutoConfigurationTest {


  @Nested
  @DisplayName("with default properties")
  class WithDefaultProperties {

    private ApplicationContextRunner runner() {
      return new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(OutboxAutoConfiguration.class));
    }

    @Test
    void when_default_properties_expect_core_outbox_beans_registered() {
      runner().withBean("mockObjectMapper", ObjectMapper.class, () -> Mockito.mock(ObjectMapper.class))
          .withBean("mockBindingService", BindingServiceProperties.class, () -> Mockito.mock(BindingServiceProperties.class))
          .withBean("mockStreamBridge", StreamBridge.class, () -> Mockito.mock(StreamBridge.class))
          .withBean("mockEventPublisher", ApplicationEventPublisher.class,
              () -> Mockito.mock(ApplicationEventPublisher.class))
          .withBean("mockRepositories", Set.class, () -> Mockito.mock(Set.class))
          .run(context -> {
            assertThat(context).hasSingleBean(com.outbox.configuration.OutboxConfiguration.class);
            assertThat(context).hasSingleBean(OutboxPublisherTask.class);
            assertThat(context).hasSingleBean(com.outbox.engine.OutboxCreatedListener.class);
          });
    }

    @Test
    void when_default_properties_expect_preprocessors_registered() {
      runner().withBean("mockObjectMapper", ObjectMapper.class, () -> Mockito.mock(ObjectMapper.class))
          .withBean("mockBindingService", BindingServiceProperties.class, () -> Mockito.mock(BindingServiceProperties.class))
          .withBean("mockStreamBridge", StreamBridge.class, () -> Mockito.mock(StreamBridge.class))
          .withBean("mockEventPublisher", ApplicationEventPublisher.class,
              () -> Mockito.mock(ApplicationEventPublisher.class))
          .withBean("mockRepositories", Set.class, () -> Mockito.mock(Set.class))
          .run(context -> {
            assertThat(context).hasSingleBean(OutboxDomainEntityPreProcessorImpl.class);
            assertThat(context).hasSingleBean(OutboxSnapshotEntityPreProcessorImpl.class);
            assertThat(context).hasSingleBean(OutboxEntityPostProcessorImpl.class);
          });
    }

    @Test
    void when_default_properties_expect_scheduled_service_registered() {
      runner().withBean("mockObjectMapper", ObjectMapper.class, () -> Mockito.mock(ObjectMapper.class))
          .withBean("mockBindingService", BindingServiceProperties.class, () -> Mockito.mock(BindingServiceProperties.class))
          .withBean("mockStreamBridge", StreamBridge.class, () -> Mockito.mock(StreamBridge.class))
          .withBean("mockEventPublisher", ApplicationEventPublisher.class,
              () -> Mockito.mock(ApplicationEventPublisher.class))
          .withBean("mockRepositories", Set.class, () -> Mockito.mock(Set.class))
          .run(context -> {
            assertThat(context).hasSingleBean(com.outbox.scheduler.OutboxScheduledService.class);
          });
    }
  }

  @Nested
  @DisplayName("when outbox features explicitly disabled")
  class WhenOutboxDisabled {

    private ApplicationContextRunner baseRunnerWithMocks() {
      return new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(OutboxAutoConfiguration.class))
          .withBean("mockObjectMapper", ObjectMapper.class, () -> Mockito.mock(ObjectMapper.class))
          .withBean("mockBindingService", BindingServiceProperties.class, () -> Mockito.mock(BindingServiceProperties.class))
          .withBean("mockStreamBridge", StreamBridge.class, () -> Mockito.mock(StreamBridge.class))
          .withBean("mockEventPublisher", ApplicationEventPublisher.class,
              () -> Mockito.mock(ApplicationEventPublisher.class))
          .withBean("mockRepositories", Set.class, () -> Mockito.mock(Set.class))
          .withPropertyValues(
              "outbox.enableSchedule=false",
              "outbox.enableOutboxSend=false",
              "outbox.enableSnapshotSend=false");
    }

    @Test
    void when_disabled_expect_domain_preprocessor_absent() {
      this.baseRunnerWithMocks().run(context -> assertThat(context).doesNotHaveBean(OutboxDomainEntityPreProcessorImpl.class));
    }

    @Test
    void when_disabled_expect_snapshot_preprocessor_absent() {
      this.baseRunnerWithMocks().run(context -> assertThat(context).doesNotHaveBean(OutboxSnapshotEntityPreProcessorImpl.class));
    }
  }
}
