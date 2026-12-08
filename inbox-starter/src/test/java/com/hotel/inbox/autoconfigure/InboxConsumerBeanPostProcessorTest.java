package com.hotel.inbox.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.hotel.inbox.InboxConsumer;
import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.InboxResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

class InboxConsumerBeanPostProcessorTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner().withUserConfiguration(ConsumerConfiguration.class);

  @Test
  void processesAnnotatedConsumerUsingPostgresqlInbox() {
    this.contextRunner.run(context -> {
      final RecordingInboxProcessor processor = context.getBean(
          "postgresqlInboxProcessor", RecordingInboxProcessor.class);
      final AtomicInteger deliveries = context.getBean("deliveries", AtomicInteger.class);

      context.getBean("postgresqlConsumer", Consumer.class)
          .accept(MessageBuilder.withPayload(new TestEvent("event-1")).build());

      assertThat(processor.consumerId).isEqualTo("hotel-projection");
      assertThat(processor.idempotenceId).isEqualTo("event-1");
      assertThat(deliveries).hasValue(1);
    });
  }

  @Test
  void routesAnnotatedConsumerToMongoAndSkipsDuplicate() {
    this.contextRunner.run(context -> {
      final RecordingInboxProcessor processor = context.getBean("mongoInboxProcessor", RecordingInboxProcessor.class);
      processor.duplicate = true;
      final AtomicInteger deliveries = context.getBean("deliveries", AtomicInteger.class);

      context.getBean("mongoConsumer", Consumer.class)
          .accept(MessageBuilder.withPayload(new TestEvent("event-2")).build());

      assertThat(processor.consumerId).isEqualTo("country-projection");
      assertThat(processor.idempotenceId).isEqualTo("event-2");
      assertThat(processor.result).isEqualTo(InboxResult.DUPLICATE);
      assertThat(deliveries).hasValue(0);
    });
  }

  @Test
  void leavesConsumerWithoutInboxAnnotationUnproxied() {
    this.contextRunner.run(context -> {
      final RecordingInboxProcessor processor = context.getBean(
          "postgresqlInboxProcessor", RecordingInboxProcessor.class);
      final AtomicInteger deliveries = context.getBean("deliveries", AtomicInteger.class);

      context.getBean("unannotatedConsumer", Consumer.class)
          .accept(MessageBuilder.withPayload(new TestEvent("event-3")).build());

      assertThat(processor.consumerId).isNull();
      assertThat(deliveries).hasValue(1);
    });
  }

  @Test
  void rejectsPayloadWithoutEventId() {
    this.contextRunner.run(context -> assertThatThrownBy(() ->
        context.getBean("postgresqlConsumer", Consumer.class)
            .accept(MessageBuilder.withPayload(new Object()).build()))
        .isInstanceOf(RuntimeException.class));
  }

  @Configuration(proxyBeanMethods = false)
  public static class ConsumerConfiguration {

    @Bean
    static BeanPostProcessor inboxConsumerBeanPostProcessor(
        final ConfigurableListableBeanFactory beanFactory) {
      return new InboxConsumerBeanPostProcessor(beanFactory);
    }

    @Bean("postgresqlInboxProcessor")
    public RecordingInboxProcessor postgresqlInboxProcessor() {
      return new RecordingInboxProcessor();
    }

    @Bean("mongoInboxProcessor")
    public RecordingInboxProcessor mongoInboxProcessor() {
      return new RecordingInboxProcessor();
    }

    @Bean
    public AtomicInteger deliveries() {
      return new AtomicInteger();
    }

    @Bean
    @InboxConsumer(consumerId = "hotel-projection")
    public Consumer<Message<TestEvent>> postgresqlConsumer(final AtomicInteger deliveries) {
      return message -> deliveries.incrementAndGet();
    }

    @Bean
    @InboxConsumer(consumerId = "country-projection", backend = InboxConsumer.Backend.MONGODB)
    public Consumer<Message<TestEvent>> mongoConsumer(final AtomicInteger deliveries) {
      return message -> deliveries.incrementAndGet();
    }

    @Bean
    public Consumer<Message<TestEvent>> unannotatedConsumer(final AtomicInteger deliveries) {
      return message -> deliveries.incrementAndGet();
    }
  }

  private static final class RecordingInboxProcessor implements InboxProcessor {

    private String consumerId;
    private String idempotenceId;
    private InboxResult result;
    private boolean duplicate;

    @Override
    public InboxResult processOnce(
        final String consumerId, final String idempotenceId, final Runnable handler) {
      this.consumerId = consumerId;
      this.idempotenceId = idempotenceId;
      if (this.duplicate) {
        this.result = InboxResult.DUPLICATE;
        return this.result;
      }
      handler.run();
      this.result = InboxResult.PROCESSED;
      return this.result;
    }
  }

  private record TestEvent(String eventId) {
  }
}
