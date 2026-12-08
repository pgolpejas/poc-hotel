package com.hotel.inbox.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.function.Consumer;

import com.hotel.inbox.InboxConsumer;
import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.InboxResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.GenericBeanDefinition;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

class InboxConsumerBeanPostProcessorEdgeCasesTest {

  @Test
  void leavesNonConsumerAndConsumerWithoutBeanDefinitionUnchanged() {
    final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    final InboxConsumerBeanPostProcessor processor = new InboxConsumerBeanPostProcessor(beanFactory);
    final Object nonConsumer = new Object();
    final Consumer<Message<TestEvent>> consumer = message -> { };

    assertThat(processor.postProcessAfterInitialization(nonConsumer, "nonConsumer")).isSameAs(nonConsumer);
    assertThat(processor.postProcessAfterInitialization(consumer, "missingDefinition")).isSameAs(consumer);
  }

  @Test
  void leavesConsumerWithoutFactoryMetadataUnchanged() {
    final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    beanFactory.registerBeanDefinition("consumer", new RootBeanDefinition());
    final Consumer<Message<TestEvent>> consumer = message -> { };

    assertThat(new InboxConsumerBeanPostProcessor(beanFactory)
        .postProcessAfterInitialization(consumer, "consumer")).isSameAs(consumer);
  }

  @Test
  void leavesConsumerWhenFactoryMethodMetadataIsIncomplete() {
    final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    final RootBeanDefinition beanDefinition = new RootBeanDefinition();
    beanDefinition.setFactoryBeanName("consumerFactory");
    beanFactory.registerBeanDefinition("consumer", beanDefinition);

    final Consumer<Message<TestEvent>> consumer = message -> { };
    assertThat(new InboxConsumerBeanPostProcessor(beanFactory)
        .postProcessAfterInitialization(consumer, "consumer")).isSameAs(consumer);
  }

  @Test
  void failsWhenFactoryBeanTypeCannotBeResolved() {
    final ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
    final RootBeanDefinition beanDefinition = new RootBeanDefinition();
    beanDefinition.setFactoryBeanName("missingFactory");
    beanDefinition.setFactoryMethodName("consumer");
    when(beanFactory.containsBeanDefinition("consumer")).thenReturn(true);
    when(beanFactory.getBeanDefinition("consumer")).thenReturn(beanDefinition);
    when(beanFactory.getType("missingFactory")).thenReturn(null);

    assertThatThrownBy(() -> new InboxConsumerBeanPostProcessor(beanFactory)
        .postProcessAfterInitialization((Consumer<Message<TestEvent>>) message -> { }, "consumer"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Cannot resolve consumer bean factory type");
  }

  @Test
  void findsAnnotatedFactoryMethodWhenSpringHasNotResolvedItYet() {
    final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    final RecordingInboxProcessor inboxProcessor = new RecordingInboxProcessor();
    final ConsumerFactory consumerFactory = new ConsumerFactory();
    beanFactory.registerSingleton("consumerFactory", consumerFactory);
    beanFactory.registerSingleton("postgresqlInboxProcessor", inboxProcessor);
    final RootBeanDefinition beanDefinition = new RootBeanDefinition();
    beanDefinition.setFactoryBeanName("consumerFactory");
    beanDefinition.setFactoryMethodName("annotatedConsumer");
    beanFactory.registerBeanDefinition("consumer", beanDefinition);

    final Consumer<Message<TestEvent>> consumer = consumerFactory.annotatedConsumer();
    @SuppressWarnings("unchecked")
    final Consumer<Message<TestEvent>> proxy = (Consumer<Message<TestEvent>>)
        new InboxConsumerBeanPostProcessor(beanFactory).postProcessAfterInitialization(consumer, "consumer");
    proxy.accept(MessageBuilder.withPayload(new TestEvent("event-1")).build());

    assertThat(inboxProcessor.consumerId).isEqualTo("fallback-consumer");
    assertThat(inboxProcessor.idempotenceId).isEqualTo("event-1");
    assertThat(inboxProcessor.handled).isTrue();
  }

  @Test
  void leavesUnannotatedMethodWhenFallbackSearchIsUsed() {
    final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    final ConsumerFactory consumerFactory = new ConsumerFactory();
    beanFactory.registerSingleton("consumerFactory", consumerFactory);
    final GenericBeanDefinition beanDefinition = new GenericBeanDefinition();
    beanDefinition.setFactoryBeanName("consumerFactory");
    beanDefinition.setFactoryMethodName("unannotatedConsumer");
    beanFactory.registerBeanDefinition("consumer", beanDefinition);
    final Consumer<Message<TestEvent>> consumer = consumerFactory.unannotatedConsumer();

    assertThat(new InboxConsumerBeanPostProcessor(beanFactory)
        .postProcessAfterInitialization(consumer, "consumer")).isSameAs(consumer);
  }

  private record TestEvent(String eventId) {
  }

  public static class ConsumerFactory {

    @InboxConsumer(consumerId = "fallback-consumer")
    public Consumer<Message<TestEvent>> annotatedConsumer() {
      return message -> { };
    }

    public Consumer<Message<TestEvent>> unannotatedConsumer() {
      return message -> { };
    }
  }

  private static final class RecordingInboxProcessor implements InboxProcessor {

    private String consumerId;
    private String idempotenceId;
    private boolean handled;

    @Override
    public InboxResult processOnce(
        final String consumerId, final String idempotenceId, final Runnable handler) {
      this.consumerId = consumerId;
      this.idempotenceId = idempotenceId;
      handler.run();
      this.handled = true;
      return InboxResult.PROCESSED;
    }
  }
}
