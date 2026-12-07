package com.masters.domain.event;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

public record MasterDataDomainEvent(
    String eventId,
    String eventType,
    String entityType,
    String aggregateId,
    Instant occurredOn,
    String triggeredBy,
    int version,
    List<FieldChange> changes,
    MasterDataState state) implements DomainEvent {

  public MasterDataDomainEvent {
    changes = List.copyOf(changes);
    occurredOn = occurredOn.truncatedTo(ChronoUnit.MILLIS);
  }

  public static MasterDataDomainEvent created(final String entityType, final String aggregateId,
      final Instant occurredOn, final String triggeredBy, final int version, final MasterDataState state) {
    return new MasterDataDomainEvent(UUID.randomUUID().toString(), entityType + "Created", entityType,
        aggregateId, occurredOn, triggeredBy, version, List.of(), state);
  }

  public static MasterDataDomainEvent updated(final String entityType, final String aggregateId,
      final Instant occurredOn, final String triggeredBy, final int version,
      final List<FieldChange> changes, final MasterDataState state) {
    return new MasterDataDomainEvent(UUID.randomUUID().toString(), entityType + "Updated", entityType,
        aggregateId, occurredOn, triggeredBy, version, changes, state);
  }

  public static MasterDataDomainEvent deleted(final String entityType, final String aggregateId,
      final Instant occurredOn, final String triggeredBy, final int version) {
    return new MasterDataDomainEvent(UUID.randomUUID().toString(), entityType + "Deleted", entityType,
        aggregateId, occurredOn, triggeredBy, version, List.of(), null);
  }

  public String getAggregateId() {
    return this.aggregateId;
  }

  public String getActionType() {
    return this.eventType;
  }
}
