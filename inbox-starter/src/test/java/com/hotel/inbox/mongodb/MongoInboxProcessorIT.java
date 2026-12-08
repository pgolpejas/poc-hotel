package com.hotel.inbox.mongodb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;

import com.hotel.inbox.InboxResult;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

@Testcontainers
class MongoInboxProcessorIT {

  private static final String DATABASE = "inbox_it";

  private static final String INBOX_COLLECTION = "inbox_message";

  private static final String SIDE_EFFECT_COLLECTION = "inbox_test_side_effect";

  @Container
  private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0.14").withReplicaSet();

  private static MongoClient mongoClient;

  private static SimpleMongoClientDatabaseFactory databaseFactory;

  private MongoTemplate mongoTemplate;

  private MongoInboxProcessor processor;

  @BeforeEach
  void setUp() {
    if (databaseFactory == null) {
      mongoClient = MongoClients.create(MONGO.getReplicaSetUrl());
      databaseFactory = new SimpleMongoClientDatabaseFactory(mongoClient, DATABASE);
    }
    this.mongoTemplate = new MongoTemplate(databaseFactory);
    this.mongoTemplate.dropCollection(INBOX_COLLECTION);
    this.mongoTemplate.dropCollection(SIDE_EFFECT_COLLECTION);
    this.mongoTemplate.createCollection(SIDE_EFFECT_COLLECTION);
    MongoInboxProcessor.ensureUniqueIndex(this.mongoTemplate, INBOX_COLLECTION);
    this.processor = new MongoInboxProcessor(
        this.mongoTemplate,
        new TransactionTemplate(new MongoTransactionManager(databaseFactory)),
        INBOX_COLLECTION);
  }

  @AfterAll
  static void closeClient() {
    if (mongoClient != null) {
      mongoClient.close();
    }
    databaseFactory = null;
    mongoClient = null;
  }

  @Test
  void skipsDuplicateIdsAndScopesThemToConsumer() {
    final AtomicInteger handled = new AtomicInteger();

    assertThat(this.processor.processOnce("integration-consumer", "event-1", handled::incrementAndGet))
        .isEqualTo(InboxResult.PROCESSED);
    assertThat(this.processor.processOnce("integration-consumer", "event-1", handled::incrementAndGet))
        .isEqualTo(InboxResult.DUPLICATE);

    final MongoInboxProcessor otherConsumer = new MongoInboxProcessor(
        this.mongoTemplate,
        new TransactionTemplate(new MongoTransactionManager(databaseFactory)),
        INBOX_COLLECTION);
    assertThat(otherConsumer.processOnce("reservation-room-projection", "event-1", handled::incrementAndGet))
        .isEqualTo(InboxResult.PROCESSED);
    assertThat(handled).hasValue(2);
  }

  @Test
  void rollsBackClaimWhenHandlerFailsSoEventCanBeRetried() {
    assertThatThrownBy(() -> this.processor.processOnce("integration-consumer", "event-rollback", () -> {
      this.mongoTemplate.insert(new Document("_id", "side-effect"), SIDE_EFFECT_COLLECTION);
      throw new IllegalStateException("handler failed");
    })).isInstanceOf(IllegalStateException.class);

    assertThat(this.mongoTemplate.count(
        Query.query(Criteria.where("idempotenceId").is("event-rollback")),
        INBOX_COLLECTION)).isZero();
    assertThat(this.mongoTemplate.count(
        Query.query(Criteria.where("_id").is("side-effect")),
        SIDE_EFFECT_COLLECTION)).isZero();

    assertThat(this.processor.processOnce("integration-consumer", "event-rollback", () -> {
    })).isEqualTo(InboxResult.PROCESSED);
  }
}
