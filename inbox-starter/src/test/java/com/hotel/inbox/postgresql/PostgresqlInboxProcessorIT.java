package com.hotel.inbox.postgresql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;

import com.hotel.inbox.InboxResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class PostgresqlInboxProcessorIT {

  @Container
  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

  private JdbcTemplate jdbcTemplate;

  private DataSourceTransactionManager transactionManager;

  private PostgresqlInboxProcessor processor;

  @BeforeEach
  void setUp() {
    final DriverManagerDataSource dataSource = new DriverManagerDataSource(
        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    this.jdbcTemplate = new JdbcTemplate(dataSource);
    new ResourceDatabasePopulator(new ClassPathResource("db/inbox/schema-postgresql.sql")).execute(dataSource);
    this.jdbcTemplate.update("DELETE FROM inbox_message");
    this.jdbcTemplate.execute("""
        CREATE TABLE IF NOT EXISTS inbox_test_side_effect (
            id VARCHAR(100) PRIMARY KEY
        )
        """);
    this.jdbcTemplate.update("DELETE FROM inbox_test_side_effect");
    this.transactionManager = new DataSourceTransactionManager(dataSource);
    this.processor = new PostgresqlInboxProcessor(
        this.jdbcTemplate,
        new TransactionTemplate(this.transactionManager));
  }

  @Test
  void skipsDuplicateIdsAndScopesThemToConsumer() {
    final AtomicInteger handled = new AtomicInteger();

    assertThat(this.processor.processOnce("integration-consumer", "event-1", handled::incrementAndGet))
        .isEqualTo(InboxResult.PROCESSED);
    assertThat(this.processor.processOnce("integration-consumer", "event-1", handled::incrementAndGet))
        .isEqualTo(InboxResult.DUPLICATE);

    final PostgresqlInboxProcessor otherConsumer = new PostgresqlInboxProcessor(
        this.jdbcTemplate,
        new TransactionTemplate(this.transactionManager));
    assertThat(otherConsumer.processOnce("reservation-room-projection", "event-1", handled::incrementAndGet))
        .isEqualTo(InboxResult.PROCESSED);
    assertThat(handled).hasValue(2);
  }

  @Test
  void rollsBackClaimWhenHandlerFailsSoEventCanBeRetried() {
    assertThatThrownBy(() -> this.processor.processOnce("integration-consumer", "event-rollback", () -> {
      this.jdbcTemplate.update("INSERT INTO inbox_test_side_effect (id) VALUES (?)", "side-effect");
      throw new IllegalStateException("handler failed");
    })).isInstanceOf(IllegalStateException.class);

    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM inbox_message WHERE idempotence_id = ?", Integer.class, "event-rollback")).isZero();
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM inbox_test_side_effect", Integer.class)).isZero();
    assertThat(this.processor.processOnce("integration-consumer", "event-rollback", () -> {
    })).isEqualTo(InboxResult.PROCESSED);
  }
}
