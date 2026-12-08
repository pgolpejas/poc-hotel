package com.hotel.inbox.mongodb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicInteger;

import com.hotel.inbox.InboxResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class MongoInboxProcessorTest {

  private MongoTemplate mongoTemplate;

  private RecordingTransactionManager transactionManager;

  private MongoInboxProcessor processor;

  @BeforeEach
  void setUp() {
    this.mongoTemplate = mock(MongoTemplate.class);
    this.transactionManager = new RecordingTransactionManager();
    this.processor = new MongoInboxProcessor(
        this.mongoTemplate,
        new TransactionTemplate(this.transactionManager),
        "inbox_message");
  }

  @Test
  void processesNewEvent() {
    final AtomicInteger handled = new AtomicInteger();

    final InboxResult result = this.processor.processOnce("consumer-a", "event-1", handled::incrementAndGet);

    assertThat(result).isEqualTo(InboxResult.PROCESSED);
    assertThat(handled).hasValue(1);
    assertThat(this.transactionManager.commits).isEqualTo(1);
  }

  @Test
  void skipsDuplicateEventAndRollsBackClaimTransaction() {
    doThrow(new DuplicateKeyException("duplicate inbox key"))
        .when(this.mongoTemplate).insert(
            any(MongoInboxProcessor.MongoInboxDocument.class), org.mockito.ArgumentMatchers.eq("inbox_message"));
    final AtomicInteger handled = new AtomicInteger();

    final InboxResult result = this.processor.processOnce("consumer-a", "event-1", handled::incrementAndGet);

    assertThat(result).isEqualTo(InboxResult.DUPLICATE);
    assertThat(handled).hasValue(0);
    assertThat(this.transactionManager.commits).isZero();
    assertThat(this.transactionManager.rollbacks).isEqualTo(1);
  }

  @Test
  void rollsBackInboxClaimWhenHandlerFails() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer-a", "event-1", () -> {
      throw new IllegalStateException("handler failed");
    })).isInstanceOf(IllegalStateException.class);

    assertThat(this.transactionManager.commits).isZero();
    assertThat(this.transactionManager.rollbacks).isEqualTo(1);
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
  void rejectsBlankEventId() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer-a", " ", () -> {
    })).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("idempotenceId must not be blank");
  }

  @Test
  void rejectsNullEventId() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer-a", null, () -> {
    })).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("idempotenceId must not be blank");
  }

  @Test
  void rejectsNullHandler() {
    assertThatThrownBy(() -> this.processor.processOnce("consumer-a", "event-1", null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("handler must not be null");
  }

  @Test
  void createsUniqueCompoundIndex() {
    final IndexOperations indexOperations = mock(IndexOperations.class);
    when(this.mongoTemplate.indexOps("inbox_message")).thenReturn(indexOperations);

    MongoInboxProcessor.ensureUniqueIndex(this.mongoTemplate, "inbox_message");

    verify(indexOperations).createIndex(any(Index.class));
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
