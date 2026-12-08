package com.hotel.inbox.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Statement;

import javax.sql.DataSource;

import com.hotel.inbox.InboxProcessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.transaction.PlatformTransactionManager;

class InboxAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(InboxAutoConfiguration.class));

  @Test
  void createsPostgresqlProcessorWhenEnabled() {
    this.contextRunner
        .withBean(DataSource.class, () -> mock(DataSource.class))
        .withBean("transactionManager", PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
        .withPropertyValues("inbox.enabled=true", "inbox.postgresql.enabled=true")
        .run(context -> assertThat(context).hasSingleBean(InboxProcessor.class));
  }

  @Test
  void initializesPostgresqlSchemaWhenConfigured() throws Exception {
    final DataSource dataSource = mock(DataSource.class);
    final Connection connection = mock(Connection.class);
    final DatabaseMetaData metadata = mock(DatabaseMetaData.class);
    final Statement statement = mock(Statement.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.getMetaData()).thenReturn(metadata);
    when(metadata.getDatabaseProductName()).thenReturn("PostgreSQL");
    when(connection.createStatement()).thenReturn(statement);
    when(statement.getUpdateCount()).thenReturn(-1);
    final var initializer =
        new InboxAutoConfiguration.PostgresqlConfiguration().inboxPostgresqlSchemaInitializer(dataSource);

    initializer.afterPropertiesSet();

    verify(statement).execute(org.mockito.ArgumentMatchers.contains("CREATE TABLE"));
    verify(connection).commit();
  }

  @Test
  void doesNotCreateProcessorWhenDisabled() {
    this.contextRunner
        .withBean(DataSource.class, () -> mock(DataSource.class))
        .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
        .run(context -> assertThat(context).doesNotHaveBean(InboxProcessor.class));
  }

  @Test
  void createsMongoProcessorAndUniqueIndexWhenEnabled() {
    final MongoTemplate mongoTemplate = mock(MongoTemplate.class);
    final IndexOperations indexOperations = mock(IndexOperations.class);
    when(mongoTemplate.indexOps("inbox_message")).thenReturn(indexOperations);
    when(indexOperations.createIndex(any(IndexDefinition.class))).thenReturn("uq_inbox_consumer_idempotence");

    this.contextRunner
        .withBean(MongoTemplate.class, () -> mongoTemplate)
        .withBean(MongoDatabaseFactory.class, () -> mock(MongoDatabaseFactory.class))
        .withPropertyValues("inbox.enabled=true", "inbox.mongodb.enabled=true")
        .run(context -> assertThat(context).hasSingleBean(InboxProcessor.class));
  }

  @Test
  void createsBothAdaptersWhenBothPersistenceBackendsAreAvailable() {
    final MongoTemplate mongoTemplate = mock(MongoTemplate.class);
    final IndexOperations indexOperations = mock(IndexOperations.class);
    when(mongoTemplate.indexOps("inbox_message")).thenReturn(indexOperations);
    when(indexOperations.createIndex(any(IndexDefinition.class))).thenReturn("uq_inbox_consumer_idempotence");

    this.contextRunner
        .withBean(DataSource.class, () -> mock(DataSource.class))
        .withBean("transactionManager", PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
        .withBean(MongoTemplate.class, () -> mongoTemplate)
        .withBean(MongoDatabaseFactory.class, () -> mock(MongoDatabaseFactory.class))
        .withPropertyValues(
            "inbox.enabled=true",
            "inbox.postgresql.enabled=true",
            "inbox.mongodb.enabled=true")
        .run(context -> {
          assertThat(context).hasBean("postgresqlInboxProcessor");
          assertThat(context).hasBean("mongoInboxProcessor");
          assertThat(context.getBean(InboxProcessor.class))
              .isSameAs(context.getBean("postgresqlInboxProcessor"));
        });
  }

  @Test
  void preservesExistingPrimaryTransactionManagerWhenBothAdaptersAreEnabled() {
    final ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
    final BeanDefinition primaryDefinition = mock(BeanDefinition.class);
    final BeanDefinition transactionManagerDefinition = mock(BeanDefinition.class);
    when(beanFactory.getBeanNamesForType(PlatformTransactionManager.class, true, false))
        .thenReturn(new String[] {"primaryTransactionManager", "transactionManager"});
    when(beanFactory.containsBeanDefinition("primaryTransactionManager")).thenReturn(true);
    when(beanFactory.containsBeanDefinition("transactionManager")).thenReturn(true);
    when(beanFactory.getBeanDefinition("primaryTransactionManager")).thenReturn(primaryDefinition);
    when(beanFactory.getBeanDefinition("transactionManager")).thenReturn(transactionManagerDefinition);
    when(primaryDefinition.isPrimary()).thenReturn(true);

    final BeanFactoryPostProcessor postProcessor =
        InboxAutoConfiguration.PostgresqlConfiguration.primaryPostgresqlTransactionManager(beanFactory);
    postProcessor.postProcessBeanFactory(beanFactory);

    verify(transactionManagerDefinition, never()).setPrimary(true);
  }

  @Test
  void doesNothingWhenNoTransactionManagerDefinitionExists() {
    final ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
    when(beanFactory.getBeanNamesForType(PlatformTransactionManager.class, true, false))
        .thenReturn(new String[0]);

    final BeanFactoryPostProcessor postProcessor =
        InboxAutoConfiguration.PostgresqlConfiguration.primaryPostgresqlTransactionManager(beanFactory);
    postProcessor.postProcessBeanFactory(beanFactory);

    verify(beanFactory, never()).getBeanDefinition("transactionManager");
  }
}
