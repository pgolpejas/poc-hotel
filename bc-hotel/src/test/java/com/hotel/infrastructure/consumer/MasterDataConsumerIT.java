package com.hotel.infrastructure.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.hotel.core.domain.exception.CustomValidationException;
import com.hotel.infrastructure.repository.MasterDataProjectionStore;
import com.hotel.utils.BaseITTest;
import com.masters.event.v1.AdministrativeDivisionEvent;
import com.masters.event.v1.AdministrativeDivisionState;
import com.masters.event.v1.CountryEvent;
import com.masters.event.v1.CountryState;
import com.masters.event.v1.MunicipalityEvent;
import com.masters.event.v1.MunicipalityState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

class MasterDataConsumerIT extends BaseITTest {

  private static final String COUNTRY_ID = "ES";
  private static final String DIVISION_ID = "d17a97f6-7fa0-4301-b498-128d78860828";
  private static final String MUNICIPALITY_ID = "d27a97f6-7fa0-4301-b498-128d78860828";

  @Autowired
  @Qualifier("handleMasterCountry")
  private Consumer<Message<CountryEvent>> handleMasterCountry;

  @Autowired
  @Qualifier("handleMasterAdministrativeDivision")
  private Consumer<Message<AdministrativeDivisionEvent>> handleMasterAdministrativeDivision;

  @Autowired
  @Qualifier("handleMasterMunicipality")
  private Consumer<Message<MunicipalityEvent>> handleMasterMunicipality;

  @Autowired
  private MasterDataProjectionStore projectionStore;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void consumes_compacted_master_events_and_validates_hotel_address_from_postgres() {
    this.handleMasterCountry.accept(
        MessageBuilder.withPayload(this.countryEvent("CountryCreated", 0, true)).build());
    this.handleMasterAdministrativeDivision.accept(
        MessageBuilder.withPayload(this.divisionEvent("AdministrativeDivisionCreated", 0, "Madrid", true)).build());
    this.handleMasterMunicipality.accept(
        MessageBuilder.withPayload(this.municipalityEvent("MunicipalityCreated", 0, "Madrid", true)).build());

    this.projectionStore.validate("esp", "madrid", "MAD");
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_country_projection", Integer.class)).isEqualTo(1);
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_administrative_division_projection", Integer.class)).isEqualTo(1);
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_municipality_projection", Integer.class)).isEqualTo(1);

    this.handleMasterCountry.accept(
        MessageBuilder.withPayload(this.countryEvent("CountryUpdated", 1, true)).build());
    this.handleMasterAdministrativeDivision.accept(
        MessageBuilder.withPayload(this.divisionEvent(
            "AdministrativeDivisionUpdated", 1, "Comunidad de Madrid", true)).build());
    this.handleMasterMunicipality.accept(
        MessageBuilder.withPayload(this.municipalityEvent("MunicipalityUpdated", 1, "Madrid capital", true))
            .build());
    this.projectionStore.validate("ESP", "Comunidad de Madrid", "Madrid capital");

    this.handleMasterMunicipality.accept(
        MessageBuilder.withPayload(this.municipalityEvent("MunicipalityDeleted", 2, null, null)).build());
    this.handleMasterAdministrativeDivision.accept(
        MessageBuilder.withPayload(this.divisionEvent("AdministrativeDivisionDeleted", 2, null, null)).build());
    this.handleMasterCountry.accept(
        MessageBuilder.withPayload(this.countryEvent("CountryDeleted", 2, null)).build());

    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_country_projection", Integer.class)).isZero();
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_administrative_division_projection", Integer.class)).isZero();
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_municipality_projection", Integer.class)).isZero();
    assertThatThrownBy(() -> this.projectionStore.validate("ES", "Madrid", "Madrid"))
        .isInstanceOf(CustomValidationException.class)
        .hasMessageContaining("country");
  }

  @Test
  void discards_duplicate_event_for_same_consumer() {
    final CountryEvent event = this.countryEvent("CountryCreated", 0, true);
    final var message = MessageBuilder.withPayload(event).build();

    this.handleMasterCountry.accept(message);
    this.handleMasterCountry.accept(message);

    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM master_country_projection", Integer.class)).isEqualTo(1);
    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM inbox_message WHERE consumer_id = ? AND idempotence_id = ?",
        Integer.class, "group-hotel-master-country-consumer", event.getEventId().toString())).isEqualTo(1);
  }

  @Test
  void sameEventIdCanBeProcessedByDifferentConsumers() {
    final String eventId = UUID.randomUUID().toString();
    final CountryEvent country = this.countryEvent("CountryCreated", 0, true);
    country.setEventId(eventId);
    final MunicipalityEvent municipality = this.municipalityEvent("MunicipalityCreated", 0, "Madrid", true);
    municipality.setEventId(eventId);

    this.handleMasterCountry.accept(MessageBuilder.withPayload(country).build());
    this.handleMasterMunicipality.accept(MessageBuilder.withPayload(municipality).build());

    assertThat(this.jdbcTemplate.queryForObject(
        "SELECT count(*) FROM inbox_message WHERE idempotence_id = ?", Integer.class, eventId)).isEqualTo(2);
  }

  private CountryEvent countryEvent(
      final String eventType, final int version, final Boolean active) {
    return CountryEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType(eventType)
        .setAggregateId(COUNTRY_ID)
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(version)
        .setChanges(List.of())
        .setState(active == null ? null : CountryState.newBuilder()
            .setIsoAlpha2(COUNTRY_ID)
            .setIsoAlpha3("ESP")
            .setName("Spain")
            .setActive(active)
            .build())
        .build();
  }

  private AdministrativeDivisionEvent divisionEvent(
      final String eventType, final int version, final String name, final Boolean active) {
    return AdministrativeDivisionEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType(eventType)
        .setAggregateId(DIVISION_ID)
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(version)
        .setChanges(List.of())
        .setState(active == null ? null : AdministrativeDivisionState.newBuilder()
            .setId(DIVISION_ID)
            .setCountryId(COUNTRY_ID)
            .setCode("MD")
            .setName(name)
            .setDivisionLevel(1)
            .setActive(active)
            .build())
        .build();
  }

  private MunicipalityEvent municipalityEvent(
      final String eventType, final int version, final String name, final Boolean active) {
    return MunicipalityEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType(eventType)
        .setAggregateId(MUNICIPALITY_ID)
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(version)
        .setChanges(List.of())
        .setState(active == null ? null : MunicipalityState.newBuilder()
            .setId(MUNICIPALITY_ID)
            .setAdministrativeDivisionId(DIVISION_ID)
            .setCode("MAD")
            .setName(name)
            .setActive(active)
            .build())
        .build();
  }
}
