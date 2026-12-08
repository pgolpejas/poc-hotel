package com.hotel.inbox.mongodb;

import java.time.Instant;
import java.util.Objects;

import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.InboxResult;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.transaction.support.TransactionTemplate;

public class MongoInboxProcessor implements InboxProcessor {

  private final MongoTemplate mongoTemplate;

  private final TransactionTemplate transactionTemplate;

  private final String collection;

  public MongoInboxProcessor(
      final MongoTemplate mongoTemplate,
      final TransactionTemplate transactionTemplate,
      final String collection) {
    this.mongoTemplate = Objects.requireNonNull(mongoTemplate);
    this.transactionTemplate = Objects.requireNonNull(transactionTemplate);
    this.collection = requireText(collection, "inbox.mongodb.collection");
  }

  @Override
  public InboxResult processOnce(
      final String consumerId, final String idempotenceId, final Runnable handler) {
    final String validatedConsumerId = requireText(consumerId, "consumerId");
    final String validatedId = requireText(idempotenceId, "idempotenceId");
    Objects.requireNonNull(handler, "handler must not be null");

    try {
      return Objects.requireNonNull(this.transactionTemplate.execute(status -> {
        try {
          this.mongoTemplate.insert(
              new MongoInboxDocument(validatedConsumerId, validatedId, Instant.now()),
              this.collection);
        } catch (final DuplicateKeyException duplicate) {
          throw new DuplicateInboxDocumentException(duplicate);
        }
        handler.run();
        return InboxResult.PROCESSED;
      }));
    } catch (final DuplicateInboxDocumentException duplicate) {
      return InboxResult.DUPLICATE;
    }
  }

  public static void ensureUniqueIndex(final MongoTemplate mongoTemplate, final String collection) {
    mongoTemplate.indexOps(collection).createIndex(new Index()
        .on("consumerId", Sort.Direction.ASC)
        .on("idempotenceId", Sort.Direction.ASC)
        .unique()
        .named("uq_inbox_consumer_idempotence"));
  }

  private static String requireText(final String value, final String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value;
  }

  record MongoInboxDocument(String consumerId, String idempotenceId, Instant receivedAt) {
  }

  private static final class DuplicateInboxDocumentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private DuplicateInboxDocumentException(final DuplicateKeyException cause) {
      super(cause);
    }
  }
}
