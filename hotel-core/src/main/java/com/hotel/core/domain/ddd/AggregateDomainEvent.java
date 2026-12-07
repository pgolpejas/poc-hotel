package com.hotel.core.domain.ddd;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record AggregateDomainEvent<S>(
    String eventId,
    String eventType,
    String entityType,
    String aggregateId,
    Instant occurredOn,
    String triggeredBy,
    int version,
    List<AggregateFieldChange> changes,
    Map<String, String> traits,
    S state) implements DomainEvent {

  public AggregateDomainEvent {
    Objects.requireNonNull(eventId);
    Objects.requireNonNull(eventType);
    Objects.requireNonNull(entityType);
    Objects.requireNonNull(aggregateId);
    Objects.requireNonNull(occurredOn);
    Objects.requireNonNull(triggeredBy);
    occurredOn = occurredOn.truncatedTo(ChronoUnit.MILLIS);
    changes = List.copyOf(changes);
    traits = traits == null ? null : Map.copyOf(traits);
  }

  public static <S> AggregateDomainEvent<S> created(
      final String entityType, final String aggregateId, final Instant occurredOn,
      final String triggeredBy, final int version, final S state) {
    return create(entityType + "Created", entityType, aggregateId, occurredOn,
        triggeredBy, version, List.of(), state);
  }

  public static <S> AggregateDomainEvent<S> updated(
      final String entityType, final String aggregateId, final Instant occurredOn,
      final String triggeredBy, final int version, final List<AggregateFieldChange> changes, final S state) {
    return create(entityType + "Updated", entityType, aggregateId, occurredOn,
        triggeredBy, version, changes, state);
  }

  public static AggregateDomainEvent<Void> deleted(
      final String entityType, final String aggregateId, final Instant occurredOn,
      final String triggeredBy, final int version) {
    return deleted(entityType, aggregateId, occurredOn, triggeredBy, version, null);
  }

  public static AggregateDomainEvent<Void> deleted(
      final String entityType, final String aggregateId, final Instant occurredOn,
      final String triggeredBy, final int version, final Map<String, String> traits) {
    return create(entityType + "Deleted", entityType, aggregateId, occurredOn,
        triggeredBy, version, List.of(), null, traits);
  }

  private static <S> AggregateDomainEvent<S> create(
      final String eventType, final String entityType, final String aggregateId,
      final Instant occurredOn, final String triggeredBy, final int version,
      final List<AggregateFieldChange> changes, final S state) {
    return create(eventType, entityType, aggregateId, occurredOn, triggeredBy, version, changes, state, null);
  }

  private static <S> AggregateDomainEvent<S> create(
      final String eventType, final String entityType, final String aggregateId,
      final Instant occurredOn, final String triggeredBy, final int version,
      final List<AggregateFieldChange> changes, final S state, final Map<String, String> traits) {
    return new AggregateDomainEvent<>(UUID.randomUUID().toString(), eventType, entityType,
        aggregateId, occurredOn, triggeredBy, version, changes, traits, state);
  }

  @Override
  public String getAggregateId() {
    return this.aggregateId;
  }

  @Override
  public String getActionType() {
    return this.eventType;
  }
}
