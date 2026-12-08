package com.hotel.inbox.postgresql;

import java.util.Objects;

import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.InboxResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

public class PostgresqlInboxProcessor implements InboxProcessor {

  static final String INSERT_SQL = """
      INSERT INTO inbox_message (consumer_id, idempotence_id)
      VALUES (?, ?)
      ON CONFLICT (consumer_id, idempotence_id) DO NOTHING
      """;

  private final JdbcTemplate jdbcTemplate;

  private final TransactionTemplate transactionTemplate;

  public PostgresqlInboxProcessor(
      final JdbcTemplate jdbcTemplate,
      final TransactionTemplate transactionTemplate) {
    this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate);
    this.transactionTemplate = Objects.requireNonNull(transactionTemplate);
  }

  @Override
  public InboxResult processOnce(
      final String consumerId, final String idempotenceId, final Runnable handler) {
    final String validatedConsumerId = requireText(consumerId, "consumerId");
    final String validatedId = requireText(idempotenceId, "idempotenceId");
    Objects.requireNonNull(handler, "handler must not be null");

    return Objects.requireNonNull(this.transactionTemplate.execute(status -> {
      final int inserted = this.jdbcTemplate.update(INSERT_SQL, validatedConsumerId, validatedId);
      if (inserted == 0) {
        return InboxResult.DUPLICATE;
      }
      handler.run();
      return InboxResult.PROCESSED;
    }));
  }

  private static String requireText(final String value, final String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value;
  }
}
