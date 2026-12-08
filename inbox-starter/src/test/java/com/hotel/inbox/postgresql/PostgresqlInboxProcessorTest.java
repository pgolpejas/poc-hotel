package com.hotel.inbox.postgresql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicInteger;

import com.hotel.inbox.InboxResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class PostgresqlInboxProcessorTest {

  private JdbcTemplate jdbcTemplate;

  private RecordingTransactionManager transactionManager;

  private PostgresqlInboxProcessor processor;

  @BeforeEach
  void setUp() {
    this.jdbcTemplate = mock(JdbcTemplate.class);
    this.transactionManager = new RecordingTransactionManager();
    this.processor = new PostgresqlInboxProcessor(
        this.jdbcTemplate,
        new TransactionTemplate(this.transactionManager));
  }

  @Test
  void processesNewEvent() {
    when(this.jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    final AtomicInteger handled = new AtomicInteger();

    final InboxResult result = this.processor.processOnce(
        "reservation-hotel-projection", "event-1", handled::incrementAndGet);

    assertThat(result).isEqualTo(InboxResult.PROCESSED);
    assertThat(handled).hasValue(1);
    assertThat(this.transactionManager.commits).isEqualTo(1);
    assertThat(this.transactionManager.rollbacks).isZero();
  }

  @Test
  void skipsDuplicateEvent() {
    when(this.jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);
    final AtomicInteger handled = new AtomicInteger();

    final InboxResult result = this.processor.processOnce(
        "reservation-hotel-projection", "event-1", handled::incrementAndGet);

    assertThat(result).isEqualTo(InboxResult.DUPLICATE);
    assertThat(handled).hasValue(0);
    assertThat(this.transactionManager.commits).isEqualTo(1);
  }

  @Test
  void rollsBackInboxClaimWhenHandlerFails() {
    when(this.jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

    assertThatThrownBy(() -> this.processor.processOnce("reservation-hotel-projection", "event-1", () -> {
      throw new IllegalStateException("handler failed");
    })).isInstanceOf(IllegalStateException.class);

    assertThat(this.transactionManager.commits).isZero();
    assertThat(this.transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void rejectsBlankEventId() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer", " ", () -> {
    })).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("idempotenceId must not be blank");
  }

  @Test
  void rejectsBlankConsumerId() {
    assertThatThrownBy(() -> this.processor.processOnce(" ", "event-1", () -> {
    })).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("consumerId must not be blank");
  }

  @Test
  void rejectsNullConsumerId() {
    assertThatThrownBy(() -> this.processor.processOnce(null, "event-1", () -> {
    })).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("consumerId must not be blank");
  }

  @Test
  void rejectsNullEventId() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer", null, () -> {
    })).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("idempotenceId must not be blank");
  }

  @Test
  void rejectsNullHandler() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer", "event-1", null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("handler must not be null");
  }

  @Test
  void allowsTheSameEventForDifferentConsumers() {
    when(this.jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

    this.processor.processOnce("consumer-a", "event-1", () -> {
    });
    this.processor.processOnce("consumer-b", "event-1", () -> {
    });

    org.mockito.Mockito.verify(this.jdbcTemplate)
        .update(anyString(), org.mockito.ArgumentMatchers.eq(new Object[] {"consumer-a", "event-1"}));
    org.mockito.Mockito.verify(this.jdbcTemplate)
        .update(anyString(), org.mockito.ArgumentMatchers.eq(new Object[] {"consumer-b", "event-1"}));
  }

  private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager {

    private static final long serialVersionUID = 1L;

    private int commits;

    private int rollbacks;

    @Override
    protected Object doGetTransaction() {
      return new Object();
    }

    @Override
    protected void doBegin(final Object transaction, final TransactionDefinition definition) {
    }

    @Override
    protected void doCommit(final DefaultTransactionStatus status) {
      this.commits++;
    }

    @Override
    protected void doRollback(final DefaultTransactionStatus status) {
      this.rollbacks++;
    }
  }
}
