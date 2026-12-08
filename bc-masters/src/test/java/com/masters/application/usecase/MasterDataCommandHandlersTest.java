package com.masters.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.masters.application.command.CreateAdministrativeDivisionCommand;
import com.masters.application.command.CreateCountryCommand;
import com.masters.application.command.CreateMunicipalityCommand;
import com.masters.application.command.UpdateAdministrativeDivisionCommand;
import com.masters.application.command.UpdateCountryCommand;
import com.masters.application.command.UpdateMunicipalityCommand;
import com.masters.application.port.out.MasterDataEventPublisher;
import com.masters.domain.error.MasterDataConflictException;
import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.repository.AdministrativeDivisionStore;
import com.masters.domain.repository.CountryStore;
import com.masters.domain.repository.MunicipalityStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MasterDataCommandHandlersTest {

  private static final Instant NOW = Instant.parse("2026-12-07T10:15:30Z");
  private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

  @Test
  void countryLifecyclePersistsAndPublishesEveryChange() {
    final CountryStore store = mock(CountryStore.class);
    final MasterDataEventPublisher publisher = mock(MasterDataEventPublisher.class);
    final CountryCommandHandler handler = new CountryCommandHandler(store, publisher, CLOCK);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    final Country updated = country.update("ESP", "España", false, NOW, "test").orElseThrow();
    when(store.findById(new CountryId("ES")))
        .thenReturn(Optional.empty(), Optional.of(country), Optional.of(updated));
    when(store.existsByIsoAlpha3("ESP")).thenReturn(false);
    when(store.existsByIsoAlpha3AndIdNot("ESP", new CountryId("ES"))).thenReturn(false);

    assertThat(handler.create(new CreateCountryCommand("ES", "ESP", "Spain", true))).isEqualTo("ES");
    assertThat(handler.update("ES", new UpdateCountryCommand("ESP", "España", false))).isEqualTo("ES");
    handler.delete("ES");

    verify(store, times(2)).save(org.mockito.ArgumentMatchers.any(Country.class));
    verify(store).delete(new CountryId("ES"));
    verify(publisher, times(3)).publish(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void countryCreationAndUpdateRejectConflictsAndMissingResources() {
    final CountryStore store = mock(CountryStore.class);
    final CountryCommandHandler handler =
        new CountryCommandHandler(store, mock(MasterDataEventPublisher.class), CLOCK);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    when(store.findById(new CountryId("ES")))
        .thenReturn(Optional.of(country), Optional.empty(), Optional.of(country));
    when(store.existsByIsoAlpha3("GBR")).thenReturn(true);
    when(store.existsByIsoAlpha3AndIdNot("GBR", new CountryId("ES"))).thenReturn(true);
    final CreateCountryCommand duplicateIsoAlpha2 = new CreateCountryCommand("ES", "ESP", "Spain", true);
    final CreateCountryCommand duplicateIsoAlpha3 = new CreateCountryCommand("ES", "GBR", "Spain", true);
    final UpdateCountryCommand duplicateUpdate = new UpdateCountryCommand("GBR", "Britain", true);

    assertThatThrownBy(() -> handler.create(duplicateIsoAlpha2))
        .isInstanceOf(MasterDataConflictException.class);
    assertThatThrownBy(() -> handler.create(duplicateIsoAlpha3))
        .isInstanceOf(MasterDataConflictException.class);
    assertThatThrownBy(() -> handler.update("ES", duplicateUpdate))
        .isInstanceOf(MasterDataConflictException.class);
    assertThatThrownBy(() -> handler.delete("FR")).isInstanceOf(MasterDataNotFoundException.class);
  }

  @Test
  void divisionLifecycleChecksCountryAndPersistsEvents() {
    final CountryStore countries = mock(CountryStore.class);
    final AdministrativeDivisionStore divisions = mock(AdministrativeDivisionStore.class);
    final MasterDataEventPublisher publisher = mock(MasterDataEventPublisher.class);
    final AdministrativeDivisionCommandHandler handler =
        new AdministrativeDivisionCommandHandler(divisions, countries, publisher, CLOCK);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    final AdministrativeDivisionId id = new AdministrativeDivisionId(UUID.randomUUID());
    final AdministrativeDivision division = AdministrativeDivision.create(
        id, country.id(), "MAD", "Madrid", 1, true, new MasterDataEventContext(NOW, "test"));
    final AdministrativeDivision updated = division.update(
        "MAD", "Comunidad de Madrid", 1, false, NOW, "test").orElseThrow();
    when(countries.findById(country.id())).thenReturn(Optional.of(country));
    when(divisions.existsByCountryIdAndCode(country.id(), "MAD")).thenReturn(false);
    when(divisions.findById(id)).thenReturn(
        Optional.of(division), Optional.of(division), Optional.of(updated));
    when(divisions.existsByCountryIdAndCodeAndIdNot(country.id(), "MAD", id)).thenReturn(false);

    assertThat(handler.create(
        new CreateAdministrativeDivisionCommand("ES", "MAD", "Madrid", 1, true))).isNotNull();
    assertThat(handler.update(id.value(),
        new UpdateAdministrativeDivisionCommand("MAD", "Comunidad de Madrid", 1, false)))
        .isEqualTo(id.value());
    assertThat(handler.update(id.value(),
        new UpdateAdministrativeDivisionCommand("MAD", "Madrid", 1, true))).isEqualTo(id.value());
    handler.delete(id.value());

    verify(divisions, times(2)).save(org.mockito.ArgumentMatchers.any(AdministrativeDivision.class));
    verify(divisions).delete(id);
    verify(publisher, times(3)).publish(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void divisionCreationAndUpdateRejectMissingParentsAndConflicts() {
    final CountryStore countries = mock(CountryStore.class);
    final AdministrativeDivisionStore divisions = mock(AdministrativeDivisionStore.class);
    final AdministrativeDivisionCommandHandler handler =
        new AdministrativeDivisionCommandHandler(divisions, countries,
            mock(MasterDataEventPublisher.class), CLOCK);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    when(countries.findById(country.id())).thenReturn(Optional.empty(), Optional.of(country));
    when(divisions.existsByCountryIdAndCode(country.id(), "MAD")).thenReturn(true);
    when(divisions.findById(org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
    final CreateAdministrativeDivisionCommand duplicateDivision =
        new CreateAdministrativeDivisionCommand("ES", "MAD", "Madrid", 1, true);
    final AdministrativeDivisionId missingDivisionId = new AdministrativeDivisionId(UUID.randomUUID());
    final UUID missingDivisionUuid = missingDivisionId.value();
    final UpdateAdministrativeDivisionCommand missingDivisionUpdate =
        new UpdateAdministrativeDivisionCommand("MAD", "Madrid", 1, true);

    assertThatThrownBy(() -> handler.create(duplicateDivision))
        .isInstanceOf(MasterDataNotFoundException.class);
    assertThatThrownBy(() -> handler.create(duplicateDivision))
        .isInstanceOf(MasterDataConflictException.class);
    assertThatThrownBy(() -> handler.update(missingDivisionUuid, missingDivisionUpdate))
        .isInstanceOf(MasterDataNotFoundException.class);
    assertThatThrownBy(() -> handler.delete(missingDivisionUuid))
        .isInstanceOf(MasterDataNotFoundException.class);
  }

  @Test
  void municipalityLifecycleChecksDivisionAndPersistsEvents() {
    final AdministrativeDivisionStore divisions = mock(AdministrativeDivisionStore.class);
    final MunicipalityStore municipalities = mock(MunicipalityStore.class);
    final MasterDataEventPublisher publisher = mock(MasterDataEventPublisher.class);
    final MunicipalityCommandHandler handler =
        new MunicipalityCommandHandler(municipalities, divisions, publisher, CLOCK);
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(UUID.randomUUID());
    final AdministrativeDivision division = AdministrativeDivision.create(
        divisionId, new CountryId("ES"), "MAD", "Madrid", 1, true,
        new MasterDataEventContext(NOW, "test"));
    final MunicipalityId id = new MunicipalityId(UUID.randomUUID());
    final Municipality municipality =
        Municipality.create(id, divisionId, "MAD", "Madrid", true, NOW, "test");
    final Municipality updated =
        municipality.update("MAD", "Madrid capital", false, NOW, "test").orElseThrow();
    when(divisions.findById(divisionId)).thenReturn(Optional.of(division));
    when(municipalities.existsByAdministrativeDivisionIdAndCode(divisionId, "MAD")).thenReturn(false);
    when(municipalities.findById(id)).thenReturn(
        Optional.of(municipality), Optional.of(municipality), Optional.of(updated));
    when(municipalities.existsByAdministrativeDivisionIdAndCodeAndIdNot(divisionId, "MAD", id))
        .thenReturn(false);

    assertThat(handler.create(
        new CreateMunicipalityCommand(divisionId.value(), "MAD", "Madrid", true))).isNotNull();
    assertThat(handler.update(id.value(), new UpdateMunicipalityCommand("MAD", "Madrid capital", false)))
        .isEqualTo(id.value());
    assertThat(handler.update(id.value(), new UpdateMunicipalityCommand("MAD", "Madrid", true)))
        .isEqualTo(id.value());
    handler.delete(id.value());

    verify(municipalities, times(2)).save(org.mockito.ArgumentMatchers.any(Municipality.class));
    verify(municipalities).delete(id);
    verify(publisher, times(3)).publish(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void municipalityCreationAndUpdateRejectMissingParentsAndConflicts() {
    final AdministrativeDivisionStore divisions = mock(AdministrativeDivisionStore.class);
    final MunicipalityStore municipalities = mock(MunicipalityStore.class);
    final MunicipalityCommandHandler handler =
        new MunicipalityCommandHandler(municipalities, divisions,
            mock(MasterDataEventPublisher.class), CLOCK);
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(UUID.randomUUID());
    final AdministrativeDivision division = AdministrativeDivision.create(
        divisionId, new CountryId("ES"), "MAD", "Madrid", 1, true,
        new MasterDataEventContext(NOW, "test"));
    when(divisions.findById(divisionId)).thenReturn(Optional.empty(), Optional.of(division));
    when(municipalities.existsByAdministrativeDivisionIdAndCode(divisionId, "MAD")).thenReturn(true);
    when(municipalities.findById(org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
    final CreateMunicipalityCommand duplicateMunicipality =
        new CreateMunicipalityCommand(divisionId.value(), "MAD", "Madrid", true);
    final MunicipalityId missingMunicipalityId = new MunicipalityId(UUID.randomUUID());
    final UUID missingMunicipalityUuid = missingMunicipalityId.value();
    final UpdateMunicipalityCommand missingMunicipalityUpdate =
        new UpdateMunicipalityCommand("MAD", "Madrid", true);

    assertThatThrownBy(() -> handler.create(duplicateMunicipality))
        .isInstanceOf(MasterDataNotFoundException.class);
    assertThatThrownBy(() -> handler.create(duplicateMunicipality))
        .isInstanceOf(MasterDataConflictException.class);
    assertThatThrownBy(() -> handler.update(missingMunicipalityUuid, missingMunicipalityUpdate))
        .isInstanceOf(MasterDataNotFoundException.class);
    assertThatThrownBy(() -> handler.delete(missingMunicipalityUuid))
        .isInstanceOf(MasterDataNotFoundException.class);
  }
}
