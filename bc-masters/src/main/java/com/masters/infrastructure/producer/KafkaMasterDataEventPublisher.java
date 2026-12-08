package com.masters.infrastructure.producer;

import com.masters.application.port.out.MasterDataEventPublisher;
import com.masters.domain.event.DomainEvent;
import com.masters.domain.event.FieldChange;
import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.event.MasterDataState;
import com.masters.domain.event.MasterDataState.AdministrativeDivisionState;
import com.masters.domain.event.MasterDataState.CountryState;
import com.masters.domain.event.MasterDataState.MunicipalityState;
import com.masters.event.v1.AdministrativeDivisionEvent;
import com.masters.event.v1.AdministrativeDivisionFieldChange;
import com.masters.event.v1.CountryEvent;
import com.masters.event.v1.CountryFieldChange;
import com.masters.event.v1.MunicipalityEvent;
import com.masters.event.v1.MunicipalityFieldChange;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.cloud.stream.function.StreamBridge;

@Component
@RequiredArgsConstructor
public class KafkaMasterDataEventPublisher implements MasterDataEventPublisher {

  private static final String SCHEMA_VERSION = "1";
  private static final String COUNTRY_BINDING = "country-out-0";
  private static final String DIVISION_BINDING = "administrative-division-out-0";
  private static final String MUNICIPALITY_BINDING = "municipality-out-0";

  private final StreamBridge streamBridge;

  @Override
  public void publish(final DomainEvent domainEvent) {
    if (!(domainEvent instanceof MasterDataDomainEvent event)) {
      throw new IllegalArgumentException("Unsupported master data event: " + domainEvent.getClass().getName());
    }
    switch (event.entityType()) {
      case "Country" -> this.publishCountry(event);
      case "AdministrativeDivision" -> this.publishDivision(event);
      case "Municipality" -> this.publishMunicipality(event);
      default -> throw new IllegalArgumentException("Unsupported master data entity: " + event.entityType());
    }
  }

  private void publishCountry(final MasterDataDomainEvent event) {
    final CountryState state = event.state() == null ? null : requireState(event, CountryState.class);
    final List<CountryFieldChange> changes = event.changes().stream()
        .map(this::countryChange)
        .toList();
    final CountryEvent payload = CountryEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(changes)
        .setState(state == null ? null : com.masters.event.v1.CountryState.newBuilder()
            .setIsoAlpha2(state.isoAlpha2())
            .setIsoAlpha3(state.isoAlpha3())
            .setName(state.name())
            .setActive(state.active())
            .build())
        .build();
    this.send(COUNTRY_BINDING, event, payload);
  }

  private void publishDivision(final MasterDataDomainEvent event) {
    final AdministrativeDivisionState state = event.state() == null
        ? null : requireState(event, AdministrativeDivisionState.class);
    final List<AdministrativeDivisionFieldChange> changes = event.changes().stream()
        .map(this::divisionChange)
        .toList();
    final AdministrativeDivisionEvent payload = AdministrativeDivisionEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(changes)
        .setState(state == null ? null : com.masters.event.v1.AdministrativeDivisionState.newBuilder()
            .setId(state.id().toString())
            .setCountryId(state.countryId())
            .setCode(state.code())
            .setName(state.name())
            .setDivisionLevel(state.divisionLevel())
            .setActive(state.active())
            .build())
        .build();
    this.send(DIVISION_BINDING, event, payload);
  }

  private void publishMunicipality(final MasterDataDomainEvent event) {
    final MunicipalityState state = event.state() == null
        ? null : requireState(event, MunicipalityState.class);
    final List<MunicipalityFieldChange> changes = event.changes().stream()
        .map(this::municipalityChange)
        .toList();
    final MunicipalityEvent payload = MunicipalityEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(changes)
        .setState(state == null ? null : com.masters.event.v1.MunicipalityState.newBuilder()
            .setId(state.id().toString())
            .setAdministrativeDivisionId(state.administrativeDivisionId().toString())
            .setCode(state.code())
            .setName(state.name())
            .setActive(state.active())
            .build())
        .build();
    this.send(MUNICIPALITY_BINDING, event, payload);
  }

  private CountryFieldChange countryChange(final FieldChange change) {
    return CountryFieldChange.newBuilder()
        .setField(change.field())
        .setOldValue(change.oldValue())
        .setNewValue(change.newValue())
        .build();
  }

  private AdministrativeDivisionFieldChange divisionChange(final FieldChange change) {
    return AdministrativeDivisionFieldChange.newBuilder()
        .setField(change.field())
        .setOldValue(change.oldValue())
        .setNewValue(change.newValue())
        .build();
  }

  private MunicipalityFieldChange municipalityChange(final FieldChange change) {
    return MunicipalityFieldChange.newBuilder()
        .setField(change.field())
        .setOldValue(change.oldValue())
        .setNewValue(change.newValue())
        .build();
  }

  private void send(final String binding, final MasterDataDomainEvent event, final Object payload) {
    final Message<Object> message = MessageBuilder.withPayload(payload)
        .setHeader(KafkaHeaders.KEY, event.aggregateId())
        .setHeader("event_type", event.eventType())
        .setHeader("entity_type", event.entityType())
        .setHeader("event_id", event.eventId())
        .setHeader("occurred_on", DateTimeFormatter.ISO_INSTANT.format(event.occurredOn()))
        .setHeader("schema_version", SCHEMA_VERSION)
        .build();
    this.streamBridge.send(binding, message);
  }

  private static <S extends MasterDataState> S requireState(
      final MasterDataDomainEvent event, final Class<S> stateType) {
    if (!stateType.isInstance(event.state())) {
      throw new IllegalArgumentException("Invalid state for event " + event.eventType());
    }
    return stateType.cast(event.state());
  }
}
