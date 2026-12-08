package com.hotel.inbox.aspect;

import com.hotel.inbox.InboxProcessor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.messaging.Message;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

@Aspect
public class InboxConsumerAspect {

  private final InboxProcessor inboxProcessor;

  private final String consumerId;

  public InboxConsumerAspect(final InboxProcessor inboxProcessor, final String consumerId) {
    this.inboxProcessor = inboxProcessor;
    this.consumerId = consumerId;
  }

  @Around("execution(* java.util.function.Consumer.accept(..))")
  public Object processOnce(final ProceedingJoinPoint joinPoint) {
    if (joinPoint.getArgs().length != 1 || !(joinPoint.getArgs()[0] instanceof Message<?> message)) {
      throw new IllegalArgumentException("Inbox consumers must accept one Spring Message");
    }

    final Object payload = message.getPayload();
    if (payload == null) {
      throw new IllegalArgumentException("Inbox consumer payload must not be null");
    }
    final Object idempotenceId = new BeanWrapperImpl(payload).getPropertyValue("eventId");
    this.inboxProcessor.processOnce(
        this.consumerId,
        idempotenceId == null ? null : idempotenceId.toString(),
        () -> this.proceed(joinPoint));
    return null;
  }

  private void proceed(final ProceedingJoinPoint joinPoint) {
    try {
      joinPoint.proceed();
    } catch (final RuntimeException | Error failure) {
      throw failure;
    } catch (final Throwable failure) {
      throw new InboxHandlerException(failure);
    }
  }

  private static final class InboxHandlerException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private InboxHandlerException(final Throwable cause) {
      super(cause);
    }
  }
}
