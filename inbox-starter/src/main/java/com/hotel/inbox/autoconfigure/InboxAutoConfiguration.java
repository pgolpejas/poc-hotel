package com.hotel.inbox.autoconfigure;

import javax.sql.DataSource;

import com.hotel.inbox.InboxProcessor;
import com.hotel.inbox.InboxProperties;
import com.hotel.inbox.mongodb.MongoInboxProcessor;
import com.hotel.inbox.postgresql.PostgresqlInboxProcessor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@EnableConfigurationProperties(InboxProperties.class)
@ConditionalOnProperty(prefix = "inbox", name = "enabled", havingValue = "true")
public class InboxAutoConfiguration {

  @Bean
  static BeanPostProcessor inboxConsumerBeanPostProcessor(final ConfigurableListableBeanFactory beanFactory) {
    return new InboxConsumerBeanPostProcessor(beanFactory);
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnProperty(prefix = "inbox.postgresql", name = "enabled", havingValue = "true")
  @ConditionalOnClass({JdbcTemplate.class, PlatformTransactionManager.class})
  static class PostgresqlConfiguration {

    @Bean("postgresqlInboxProcessor")
    @Primary
    @ConditionalOnMissingBean(name = "postgresqlInboxProcessor")
    InboxProcessor postgresqlInboxProcessor(
        final DataSource dataSource,
        @Qualifier("transactionManager")
        final PlatformTransactionManager transactionManager) {
      return new PostgresqlInboxProcessor(
          new JdbcTemplate(dataSource),
          new TransactionTemplate(transactionManager));
    }

    @Bean
    @ConditionalOnProperty(prefix = "inbox.mongodb", name = "enabled", havingValue = "true")
    static BeanFactoryPostProcessor primaryPostgresqlTransactionManager(
        final ConfigurableListableBeanFactory beanFactory) {
      return factory -> {
        final boolean hasPrimaryTransactionManager = java.util.Arrays.stream(
                factory.getBeanNamesForType(PlatformTransactionManager.class, true, false))
            .filter(factory::containsBeanDefinition)
            .map(factory::getBeanDefinition)
            .anyMatch(org.springframework.beans.factory.config.BeanDefinition::isPrimary);
        if (!hasPrimaryTransactionManager && factory.containsBeanDefinition("transactionManager")) {
          factory.getBeanDefinition("transactionManager").setPrimary(true);
        }
      };
    }

    @Bean
    @ConditionalOnProperty(prefix = "inbox.postgresql", name = "initialize-schema", havingValue = "true")
    InitializingBean inboxPostgresqlSchemaInitializer(final DataSource dataSource) {
      return () -> DatabasePopulatorUtils.execute(
          new ResourceDatabasePopulator(new ClassPathResource("db/inbox/schema-postgresql.sql")),
          dataSource);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnProperty(prefix = "inbox.mongodb", name = "enabled", havingValue = "true")
  @ConditionalOnClass({MongoTemplate.class, MongoTransactionManager.class})
  static class MongoConfiguration {

    @Bean
    @ConditionalOnMissingBean(MongoTransactionManager.class)
    MongoTransactionManager inboxMongoTransactionManager(final MongoDatabaseFactory databaseFactory) {
      return new MongoTransactionManager(databaseFactory);
    }

    @Bean("mongoInboxProcessor")
    @ConditionalOnMissingBean(name = "mongoInboxProcessor")
    InboxProcessor mongoInboxProcessor(
        final MongoTemplate mongoTemplate,
        final MongoTransactionManager transactionManager,
        final InboxProperties properties) {
      return new MongoInboxProcessor(
          mongoTemplate,
          new TransactionTemplate(transactionManager),
          properties.getMongodb().getCollection());
    }

    @Bean
    InitializingBean inboxMongoIndexInitializer(final MongoTemplate mongoTemplate, final InboxProperties properties) {
      return () -> MongoInboxProcessor.ensureUniqueIndex(mongoTemplate, properties.getMongodb().getCollection());
    }
  }
}
