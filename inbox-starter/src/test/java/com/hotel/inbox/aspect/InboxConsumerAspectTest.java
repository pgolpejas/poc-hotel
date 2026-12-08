package com.hotel.inbox.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.InboxResult;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;

class InboxConsumerAspectTest {

  private final RecordingInboxProcessor inboxProcessor = new RecordingInboxProcessor();
  private final InboxConsumerAspect aspect = new InboxConsumerAspect(this.inboxProcessor, "test-consumer");

  @Test
  void runsHandlerOnceUsingEventId() throws Throwable {
    final ProceedingJoinPoint joinPoint = this.joinPoint(
        new Object[] {this.message(new TestEvent("event-1"))}, null);

    assertThat(this.aspect.processOnce(joinPoint)).isNull();

    assertThat(this.inboxProcessor.consumerId).isEqualTo("test-consumer");
    assertThat(this.inboxProcessor.idempotenceId).isEqualTo("event-1");
    assertThat(this.inboxProcessor.handlerRuns).hasValue(1);
  }

  @Test
  void passesNullEventIdToProcessorForValidation() {
    this.aspect.processOnce(this.joinPoint(
        new Object[] {this.message(new TestEvent(null))}, null));

    assertThat(this.inboxProcessor.idempotenceId).isNull();
    assertThat(this.inboxProcessor.handlerRuns).hasValue(1);
  }

  @Test
  void rejectsWrongArgumentCountAndNonMessageArguments() {
    assertThatThrownBy(() -> this.aspect.processOnce(this.joinPoint(new Object[0], null)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Inbox consumers must accept one Spring Message");
    assertThatThrownBy(() -> this.aspect.processOnce(this.joinPoint(new Object[] {"not-a-message"}, null)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Inbox consumers must accept one Spring Message");
  }

  @Test
  void rejectsMessageWithNullPayload() {
    final Message<?> message = mock(Message.class);
    when(message.getPayload()).thenReturn(null);

    assertThatThrownBy(() -> this.aspect.processOnce(this.joinPoint(new Object[] {message}, null)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Inbox consumer payload must not be null");
  }

  @Test
  void rethrowsRuntimeExceptionAndErrorFromHandler() {
    final IllegalStateException runtimeFailure = new IllegalStateException("runtime failure");
    assertThatThrownBy(() -> this.aspect.processOnce(
        this.joinPoint(new Object[] {this.message(new TestEvent("event-1"))}, runtimeFailure)))
        .isSameAs(runtimeFailure);

    final AssertionError errorFailure = new AssertionError("error failure");
    assertThatThrownBy(() -> this.aspect.processOnce(
        this.joinPoint(new Object[] {this.message(new TestEvent("event-2"))}, errorFailure)))
        .isSameAs(errorFailure);
  }

  @Test
  void wrapsCheckedExceptionFromHandler() {
    final IOException checkedFailure = new IOException("checked failure");

    assertThatThrownBy(() -> this.aspect.processOnce(
        this.joinPoint(new Object[] {this.message(new TestEvent("event-1"))}, checkedFailure)))
        .hasCause(checkedFailure);
  }

  private ProceedingJoinPoint joinPoint(final Object[] args, final Throwable failure) {
    final ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
    when(joinPoint.getArgs()).thenReturn(args);
    try {
      if (failure != null) {
        when(joinPoint.proceed()).thenThrow(failure);
      }
    } catch (final Throwable stubFailure) {
      throw new AssertionError(stubFailure);
    }
    return joinPoint;
  }

  private Message<TestEvent> message(final TestEvent event) {
    final Message<TestEvent> message = mock(Message.class);
    when(message.getPayload()).thenReturn(event);
    return message;
  }

  private record TestEvent(String eventId) {
  }

  private static final class RecordingInboxProcessor implements InboxProcessor {

    private final AtomicInteger handlerRuns = new AtomicInteger();
    private String consumerId;
    private String idempotenceId;

    @Override
    public InboxResult processOnce(
        final String consumerId, final String idempotenceId, final Runnable handler) {
      this.consumerId = consumerId;
      this.idempotenceId = idempotenceId;
      handler.run();
      this.handlerRuns.incrementAndGet();
      return InboxResult.PROCESSED;
    }
  }
}
