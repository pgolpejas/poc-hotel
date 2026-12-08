package com.masters.infrastructure.producer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.event.DomainEvent;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.event.MasterDataState.AdministrativeDivisionState;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.event.v1.CountryEvent;
import com.masters.event.v1.AdministrativeDivisionEvent;
import com.masters.event.v1.MunicipalityEvent;
import java.time.Instant;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.cloud.stream.function.StreamBridge;

class KafkaMasterDataEventPublisherTest {

  @Test
  void publishesEnvelopeWithKeyHeadersAndDeletedNullState() {
    final StreamBridge streamBridge = mock(StreamBridge.class);
    final KafkaMasterDataEventPublisher publisher = new KafkaMasterDataEventPublisher(streamBridge);
    final Instant now = Instant.parse("2026-12-07T10:15:30.123Z");
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true,
        now, "service:bc-masters");
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "M", "Madrid",
        1, true, new MasterDataEventContext(now, "service:bc-masters"));
    final Municipality municipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        division.id(), "MAD", "Madrid", true, now, "service:bc-masters");
    final MasterDataDomainEvent deleted = (MasterDataDomainEvent) municipality
        .delete(now.plusSeconds(1), "service:bc-masters").domainEvents().getFirst();

    publisher.publish(country.domainEvents().getFirst());
    publisher.publish(division.domainEvents().getFirst());
    publisher.publish(deleted);

    final org.mockito.ArgumentCaptor<Object> countryMessage = org.mockito.ArgumentCaptor.forClass(Object.class);
    verify(streamBridge).send(eq("country-out-0"), countryMessage.capture());
    final Message<?> message = (Message<?>) countryMessage.getValue();
    assertThat(message.getHeaders()).containsEntry(KafkaHeaders.KEY, "ES");
    assertThat(message.getHeaders())
        .containsEntry("event_type", "CountryCreated")
        .containsEntry("entity_type", "Country")
        .containsEntry("event_id", ((CountryEvent) message.getPayload()).getEventId())
        .containsEntry("occurred_on", now.toString())
        .containsEntry("schema_version", "1");
    assertThat(message.getPayload()).isInstanceOf(CountryEvent.class);
    assertThat(((CountryEvent) message.getPayload()).getState().getName()).isEqualTo("Spain");

    final org.mockito.ArgumentCaptor<Object> municipalityMessage =
        org.mockito.ArgumentCaptor.forClass(Object.class);
    verify(streamBridge).send(eq("municipality-out-0"), municipalityMessage.capture());
    assertThat(((MunicipalityEvent) ((Message<?>) municipalityMessage.getValue()).getPayload()).getState())
        .isNull();
  }

  @Test
  void publishesUpdatedEventsAndMapsEveryFieldChange() {
    final StreamBridge streamBridge = mock(StreamBridge.class);
    final KafkaMasterDataEventPublisher publisher = new KafkaMasterDataEventPublisher(streamBridge);
    final Instant now = Instant.parse("2026-12-07T10:15:30Z");
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "MAD", "Madrid",
        1, true, new MasterDataEventContext(now, "service:bc-masters"));
    final Country updatedCountry = Country.create(new CountryId("ES"), "ESP", "Spain", true,
        now, "service:bc-masters").update("GBR", "Great Britain", false, now.plusSeconds(1),
            "service:bc-masters").orElseThrow();
    final AdministrativeDivision updatedDivision = division.update("LDN", "London", 2, false,
        now.plusSeconds(1), "service:bc-masters").orElseThrow();
    final Municipality updatedMunicipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        division.id(), "MAD", "Madrid", true, now, "service:bc-masters")
        .update("LDN", "London", false, now.plusSeconds(1), "service:bc-masters").orElseThrow();

    publisher.publish(updatedCountry.domainEvents().getFirst());
    publisher.publish(updatedDivision.domainEvents().getFirst());
    publisher.publish(updatedMunicipality.domainEvents().getFirst());

    final org.mockito.ArgumentCaptor<Object> countryCaptor =
        org.mockito.ArgumentCaptor.forClass(Object.class);
    verify(streamBridge).send(eq("country-out-0"), countryCaptor.capture());
    final CountryEvent countryEvent = (CountryEvent) ((Message<?>) countryCaptor.getValue()).getPayload();
    assertThat(countryEvent.getChanges()).extracting("field")
        .containsExactly("isoAlpha3", "name", "active");

    final org.mockito.ArgumentCaptor<Object> divisionCaptor =
        org.mockito.ArgumentCaptor.forClass(Object.class);
    verify(streamBridge).send(eq("administrative-division-out-0"), divisionCaptor.capture());
    final AdministrativeDivisionEvent divisionEvent =
        (AdministrativeDivisionEvent) ((Message<?>) divisionCaptor.getValue()).getPayload();
    assertThat(divisionEvent.getChanges()).extracting("field")
        .containsExactly("code", "name", "divisionLevel", "active");

    final org.mockito.ArgumentCaptor<Object> municipalityCaptor =
        org.mockito.ArgumentCaptor.forClass(Object.class);
    verify(streamBridge).send(eq("municipality-out-0"), municipalityCaptor.capture());
    final MunicipalityEvent municipalityEvent =
        (MunicipalityEvent) ((Message<?>) municipalityCaptor.getValue()).getPayload();
    assertThat(municipalityEvent.getChanges()).extracting("field")
        .containsExactly("code", "name", "active");
  }

  @Test
  void rejectsUnsupportedEventsAndIncorrectAggregateStateTypes() {
    final KafkaMasterDataEventPublisher publisher =
        new KafkaMasterDataEventPublisher(mock(StreamBridge.class));
    final Instant now = Instant.parse("2026-12-07T10:15:30Z");
    final MasterDataDomainEvent unknownEntity = new MasterDataDomainEvent(
        "event-id", "UnknownCreated", "Unknown", "1", now, "test", 0, List.of(), null);
    final MasterDataDomainEvent invalidState = new MasterDataDomainEvent(
        "event-id", "CountryCreated", "Country", "ES", now, "test", 0, List.of(),
        new AdministrativeDivisionState(UUID.randomUUID(), "ES", "MAD", "Madrid", 1, true));

    assertThatThrownBy(() -> publisher.publish(mock(DomainEvent.class)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unsupported master data event");
    assertThatThrownBy(() -> publisher.publish(unknownEntity))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unsupported master data entity");
    assertThatThrownBy(() -> publisher.publish(invalidState))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Invalid state for event");
  }
}
