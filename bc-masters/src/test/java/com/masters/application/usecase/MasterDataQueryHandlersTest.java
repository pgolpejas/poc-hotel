package com.masters.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.query.SortDirection;
import com.masters.domain.repository.AdministrativeDivisionStore;
import com.masters.domain.repository.CountryStore;
import com.masters.domain.repository.MunicipalityStore;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MasterDataQueryHandlersTest {

  private static final Instant NOW = Instant.parse("2026-12-07T10:15:30Z");
  private static final PageCriteria PAGE = new PageCriteria(0, 10, "name", SortDirection.ASC);

  @Test
  void countryQueriesReturnStoredCountryAndPage() {
    final CountryStore store = mock(CountryStore.class);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    final CountryFilter filter = new CountryFilter(null, null, null, true);
    final PageResult<Country> page = new PageResult<>(List.of(country), 0, 10, 1);
    when(store.findById(country.id())).thenReturn(Optional.of(country));
    when(store.findPage(filter, PAGE)).thenReturn(page);

    final CountryQueryHandler handler = new CountryQueryHandler(store);
    assertThat(handler.getById("ES")).isEqualTo(country);
    assertThat(handler.findPage(filter, PAGE)).isEqualTo(page);
    assertThatThrownBy(() -> handler.getById("FR")).isInstanceOf(MasterDataNotFoundException.class);
  }

  @Test
  void divisionQueriesReturnStoredDivisionAndPage() {
    final AdministrativeDivisionStore store = mock(AdministrativeDivisionStore.class);
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "MAD", "Madrid",
        1, true, new MasterDataEventContext(NOW, "test"));
    final AdministrativeDivisionFilter filter = new AdministrativeDivisionFilter("ES", null, null, null, true);
    final PageResult<AdministrativeDivision> page = new PageResult<>(List.of(division), 0, 10, 1);
    when(store.findById(division.id())).thenReturn(Optional.of(division));
    when(store.findPage(filter, PAGE)).thenReturn(page);

    final AdministrativeDivisionQueryHandler handler = new AdministrativeDivisionQueryHandler(store);
    final UUID missingDivisionId = UUID.randomUUID();
    assertThat(handler.getById(division.id().value())).isEqualTo(division);
    assertThat(handler.findPage(filter, PAGE)).isEqualTo(page);
    assertThatThrownBy(() -> handler.getById(missingDivisionId))
        .isInstanceOf(MasterDataNotFoundException.class);
  }

  @Test
  void municipalityQueriesReturnStoredMunicipalityAndPage() {
    final MunicipalityStore store = mock(MunicipalityStore.class);
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(UUID.randomUUID());
    final Municipality municipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        divisionId, "MAD", "Madrid", true, NOW, "test");
    final MunicipalityFilter filter = new MunicipalityFilter(divisionId.value(), null, null, true);
    final PageResult<Municipality> page = new PageResult<>(List.of(municipality), 0, 10, 1);
    when(store.findById(municipality.id())).thenReturn(Optional.of(municipality));
    when(store.findPage(filter, PAGE)).thenReturn(page);

    final MunicipalityQueryHandler handler = new MunicipalityQueryHandler(store);
    final UUID missingMunicipalityId = UUID.randomUUID();
    assertThat(handler.getById(municipality.id().value())).isEqualTo(municipality);
    assertThat(handler.findPage(filter, PAGE)).isEqualTo(page);
    assertThatThrownBy(() -> handler.getById(missingMunicipalityId))
        .isInstanceOf(MasterDataNotFoundException.class);
  }
}
