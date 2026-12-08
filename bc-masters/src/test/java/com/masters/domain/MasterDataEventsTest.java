package com.masters.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.event.FieldChange;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MasterDataEventsTest {

  private static final Instant NOW = Instant.parse("2026-12-07T10:15:30.123Z");
  private static final String ACTOR = "service:bc-masters";

  @Test
  void updateEmitsOnlyChangedFieldsAndTheCompleteState() {
    final Country country = Country.create(new CountryId("ES"), "ESP", "España", true, NOW, ACTOR);

    final Country updated = country.update("ESP", "Spain", false, NOW.plusSeconds(1), ACTOR).orElseThrow();

    final MasterDataDomainEvent event = (MasterDataDomainEvent) updated.domainEvents().getFirst();
    assertThat(event.eventType()).isEqualTo("CountryUpdated");
    assertThat(event.getActionType()).isEqualTo("CountryUpdated");
    assertThat(event.getAggregateId()).isEqualTo("ES");
    assertThat(event.version()).isEqualTo(1);
    assertThat(event.state()).isEqualTo(
        new com.masters.domain.event.MasterDataState.CountryState("ES", "ESP", "Spain", false));
    assertThat(event.changes()).containsExactly(
        new com.masters.domain.event.FieldChange("name", "España", "Spain"),
        new com.masters.domain.event.FieldChange("active", "true", "false"));
  }

  @Test
  void noOpDoesNotEmitAndDeleteUsesNullState() {
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, ACTOR);

    assertThat(country.update("ESP", "Spain", true, NOW.plusSeconds(1), ACTOR)).isEmpty();
    assertThat(country.domainEvents()).hasSize(1);

    final MasterDataDomainEvent deleted =
        (MasterDataDomainEvent) country.delete(NOW.plusSeconds(2), ACTOR).domainEvents().getFirst();
    assertThat(deleted.eventType()).isEqualTo("CountryDeleted");
    assertThat(deleted.version()).isEqualTo(1);
    assertThat(deleted.state()).isNull();
  }

  @Test
  void allMasterAggregatesEmitCreatedEventsWithCompleteStates() {
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "M", "Madrid",
        1, true, new MasterDataEventContext(NOW, ACTOR));
    final Municipality municipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        division.id(), "MAD", "Madrid", true, NOW, ACTOR);

    final MasterDataDomainEvent divisionEvent =
        (MasterDataDomainEvent) division.domainEvents().getFirst();
    final MasterDataDomainEvent municipalityEvent =
        (MasterDataDomainEvent) municipality.domainEvents().getFirst();
    assertThat(divisionEvent.eventType()).isEqualTo("AdministrativeDivisionCreated");
    assertThat(divisionEvent.state()).isNotNull();
    assertThat(municipalityEvent.eventType()).isEqualTo("MunicipalityCreated");
    assertThat(municipalityEvent.state()).isNotNull();
  }

  @Test
  void updatesReportEveryChangedFieldForAllAggregateTypes() {
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, ACTOR);
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "MAD", "Madrid",
        1, true, new MasterDataEventContext(NOW, ACTOR));
    final Municipality municipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        division.id(), "MAD", "Madrid", true, NOW, ACTOR);

    assertThat(country.update("ESP", "Spain", true, NOW.plusSeconds(1), ACTOR)).isEmpty();
    assertThat(((MasterDataDomainEvent) country.update("GBR", "Great Britain", false,
        NOW.plusSeconds(1), ACTOR).orElseThrow().domainEvents().getFirst()).changes())
        .extracting(com.masters.domain.event.FieldChange::field)
        .containsExactly("isoAlpha3", "name", "active");
    assertThat(((MasterDataDomainEvent) division.update("LDN", "London", 2, false,
        NOW.plusSeconds(1), ACTOR).orElseThrow().domainEvents().getFirst()).changes())
        .extracting(com.masters.domain.event.FieldChange::field)
        .containsExactly("code", "name", "divisionLevel", "active");
    assertThat(division.update("MAD", "Madrid", 1, true, NOW.plusSeconds(1), ACTOR)).isEmpty();
    assertThat(((MasterDataDomainEvent) municipality.update("LDN", "London", false,
        NOW.plusSeconds(1), ACTOR).orElseThrow().domainEvents().getFirst()).changes())
        .extracting(com.masters.domain.event.FieldChange::field)
        .containsExactly("code", "name", "active");
    assertThat(municipality.update("MAD", "Madrid", true, NOW.plusSeconds(1), ACTOR)).isEmpty();
  }

  @Test
  void restoredAggregatesExposeTheirStateAndDeletesIncrementTheirVersions() {
    final UUID divisionUuid = UUID.randomUUID();
    final UUID municipalityUuid = UUID.randomUUID();
    final Country country = Country.restore(new CountryId("ES"), "ESP", "Spain", true, 4);
    final AdministrativeDivision division = AdministrativeDivision.restore(
        new AdministrativeDivisionId(divisionUuid), new CountryId("ES"),
        "MAD", "Madrid", 1, true, 3);
    final Municipality municipality = Municipality.restore(new MunicipalityId(municipalityUuid),
        division.id(), "MAD", "Madrid", true, 2);

    assertThat(country.id().value()).isEqualTo("ES");
    assertThat(country.isoAlpha3()).isEqualTo("ESP");
    assertThat(country.name()).isEqualTo("Spain");
    assertThat(country.active()).isTrue();
    assertThat(country.version()).isEqualTo(4);
    assertThat(division.id().value()).isEqualTo(divisionUuid);
    assertThat(division.countryId().value()).isEqualTo("ES");
    assertThat(division.code()).isEqualTo("MAD");
    assertThat(division.name()).isEqualTo("Madrid");
    assertThat(division.divisionLevel()).isEqualTo(1);
    assertThat(division.active()).isTrue();
    assertThat(division.version()).isEqualTo(3);
    assertThat(municipality.id().value()).isEqualTo(municipalityUuid);
    assertThat(municipality.administrativeDivisionId()).isEqualTo(division.id());
    assertThat(municipality.code()).isEqualTo("MAD");
    assertThat(municipality.name()).isEqualTo("Madrid");
    assertThat(municipality.active()).isTrue();
    assertThat(municipality.version()).isEqualTo(2);

    final MasterDataDomainEvent countryDeleted =
        (MasterDataDomainEvent) country.delete(NOW, ACTOR).domainEvents().getFirst();
    final MasterDataDomainEvent divisionDeleted =
        (MasterDataDomainEvent) division.delete(NOW, ACTOR).domainEvents().getFirst();
    final MasterDataDomainEvent municipalityDeleted =
        (MasterDataDomainEvent) municipality.delete(NOW, ACTOR).domainEvents().getFirst();
    assertThat(countryDeleted.version()).isEqualTo(5);
    assertThat(divisionDeleted.version()).isEqualTo(4);
    assertThat(municipalityDeleted.version()).isEqualTo(3);
    assertThat(countryDeleted.state()).isNull();
    assertThat(divisionDeleted.state()).isNull();
    assertThat(municipalityDeleted.state()).isNull();
    assertThat(FieldChange.of("count", 1, null))
        .isEqualTo(new FieldChange("count", "1", null));
  }
}
