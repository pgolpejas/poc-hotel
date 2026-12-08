package com.masters.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.SortDirection;
import com.masters.infrastructure.entity.AdministrativeDivisionEntity;
import com.masters.infrastructure.entity.CountryEntity;
import com.masters.infrastructure.entity.MunicipalityEntity;
import com.masters.infrastructure.repository.AdministrativeDivisionRepository;
import com.masters.infrastructure.repository.CountryRepository;
import com.masters.infrastructure.repository.MunicipalityRepository;
import java.util.Optional;
import java.util.UUID;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

class MasterDataRepositoryAdapterTest {

  @Test
  void countryAdapterMapsRepositoryOperationsAndPages() throws Exception {
    final CountryRepository repository = mock(CountryRepository.class);
    final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    final CountryRepositoryAdapter adapter = new CountryRepositoryAdapter(repository, jdbc);
    final CountryEntity entity = new CountryEntity("ES", "ESP", "Spain", true, null);
    when(repository.findById("ES")).thenReturn(Optional.of(entity));
    when(repository.existsByIsoAlpha3("ESP")).thenReturn(true);
    when(repository.existsByIsoAlpha3AndIsoAlpha2Not("GBR", "ES")).thenReturn(true);
    when(repository.save(any(CountryEntity.class))).thenAnswer(invocation -> {
      final CountryEntity saved = invocation.getArgument(0);
      return new CountryEntity(saved.isoAlpha2(), saved.isoAlpha3(), saved.name(), saved.active(),
          saved.version() == null ? 0 : saved.version() + 1);
    });
    final ResultSet resultSet = mock(ResultSet.class);
    when(resultSet.getString("iso_alpha2")).thenReturn("ES");
    when(resultSet.getString("iso_alpha3")).thenReturn("ESP");
    when(resultSet.getString("name")).thenReturn("Spain");
    when(resultSet.getBoolean("active")).thenReturn(true);
    when(resultSet.getInt("version")).thenReturn(0);
    doAnswer(invocation -> {
      final RowMapper<CountryEntity> rowMapper = invocation.getArgument(2);
      return java.util.List.of(rowMapper.mapRow(resultSet, 0));
    }).when(jdbc)
        .query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class));

    assertThat(adapter.findById(new CountryId("ES")).orElseThrow().version()).isZero();
    assertThat(adapter.existsByIsoAlpha3("ESP")).isTrue();
    assertThat(adapter.existsByIsoAlpha3AndIdNot("GBR", new CountryId("ES"))).isTrue();
    final Country created = adapter.save(Country.create(
        new CountryId("ES"), "ESP", "Spain", true, java.time.Instant.now(), "test"));
    final Country updated = adapter.save(Country.restore(
        new CountryId("ES"), "ESP", "España", true, 2));
    assertThat(created.version()).isZero();
    assertThat(updated.version()).isEqualTo(2);
    final var page = adapter.findPage(
        new CountryFilter("ES", "ESP", "Spain", true),
        new PageCriteria(0, 10, "isoAlpha2", SortDirection.ASC));
    assertThat(page.data()).hasSize(1);
    assertThat(page.data().getFirst().id().value()).isEqualTo("ES");
    assertThat(page.data().getFirst().version()).isZero();
    assertThat(page.totalElements()).isZero();
    adapter.delete(new CountryId("ES"));
    verify(repository).deleteById("ES");
  }

  @Test
  void divisionAdapterMapsRepositoryOperationsAndPages() throws Exception {
    final AdministrativeDivisionRepository repository = mock(AdministrativeDivisionRepository.class);
    final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    final AdministrativeDivisionRepositoryAdapter adapter =
        new AdministrativeDivisionRepositoryAdapter(repository, jdbc);
    final UUID divisionUuid = UUID.randomUUID();
    final AdministrativeDivisionId id = new AdministrativeDivisionId(divisionUuid);
    final AdministrativeDivisionEntity entity =
        new AdministrativeDivisionEntity(divisionUuid, "ES", "MAD", "Madrid", 1, true, null);
    when(repository.findById(divisionUuid)).thenReturn(Optional.of(entity));
    when(repository.existsByCountryIdAndCode("ES", "MAD")).thenReturn(true);
    when(repository.existsByCountryIdAndCodeAndIdNot("ES", "MAD", divisionUuid)).thenReturn(true);
    when(repository.save(any(AdministrativeDivisionEntity.class))).thenAnswer(invocation -> {
      final AdministrativeDivisionEntity saved = invocation.getArgument(0);
      return new AdministrativeDivisionEntity(saved.id(), saved.countryId(), saved.code(), saved.name(),
          saved.divisionLevel(), saved.active(), saved.version() == null ? 0 : saved.version() + 1);
    });
    final ResultSet resultSet = mock(ResultSet.class);
    when(resultSet.getObject("id", UUID.class)).thenReturn(divisionUuid);
    when(resultSet.getString("country_id")).thenReturn("ES");
    when(resultSet.getString("code")).thenReturn("MAD");
    when(resultSet.getString("name")).thenReturn("Madrid");
    when(resultSet.getInt("division_level")).thenReturn(1);
    when(resultSet.getBoolean("active")).thenReturn(true);
    when(resultSet.getInt("version")).thenReturn(0);
    doAnswer(invocation -> {
      final RowMapper<AdministrativeDivisionEntity> rowMapper = invocation.getArgument(2);
      return java.util.List.of(rowMapper.mapRow(resultSet, 0));
    }).when(jdbc)
        .query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class));

    assertThat(adapter.findById(id).orElseThrow().version()).isZero();
    assertThat(adapter.existsByCountryIdAndCode(new CountryId("ES"), "MAD")).isTrue();
    assertThat(adapter.existsByCountryIdAndCodeAndIdNot(new CountryId("ES"), "MAD", id)).isTrue();
    final AdministrativeDivision created = adapter.save(AdministrativeDivision.create(
        id, new CountryId("ES"), "MAD", "Madrid", 1, true,
        new MasterDataEventContext(java.time.Instant.now(), "test")));
    final AdministrativeDivision updated = adapter.save(AdministrativeDivision.restore(
        id, new CountryId("ES"), "MAD", "Madrid", 1, true, 2));
    assertThat(created.version()).isZero();
    assertThat(updated.version()).isEqualTo(2);
    final var page = adapter.findPage(
        new AdministrativeDivisionFilter("ES", "MAD", "Madrid", 1, true),
        new PageCriteria(0, 10, "id", SortDirection.ASC));
    assertThat(page.data()).hasSize(1);
    assertThat(page.data().getFirst().id()).isEqualTo(id);
    assertThat(page.data().getFirst().version()).isZero();
    assertThat(page.totalElements()).isZero();
    adapter.delete(id);
    verify(repository).deleteById(divisionUuid);
  }

  @Test
  void municipalityAdapterMapsRepositoryOperationsAndPages() throws Exception {
    final MunicipalityRepository repository = mock(MunicipalityRepository.class);
    final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    final MunicipalityRepositoryAdapter adapter = new MunicipalityRepositoryAdapter(repository, jdbc);
    final UUID divisionUuid = UUID.randomUUID();
    final UUID municipalityUuid = UUID.randomUUID();
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(divisionUuid);
    final MunicipalityId id = new MunicipalityId(municipalityUuid);
    final MunicipalityEntity entity =
        new MunicipalityEntity(municipalityUuid, divisionUuid, "MAD", "Madrid", true, null);
    when(repository.findById(municipalityUuid)).thenReturn(Optional.of(entity));
    when(repository.existsByAdministrativeDivisionIdAndCode(divisionUuid, "MAD")).thenReturn(true);
    when(repository.existsByAdministrativeDivisionIdAndCodeAndIdNot(divisionUuid, "MAD", municipalityUuid))
        .thenReturn(true);
    when(repository.save(any(MunicipalityEntity.class))).thenAnswer(invocation -> {
      final MunicipalityEntity saved = invocation.getArgument(0);
      return new MunicipalityEntity(saved.id(), saved.administrativeDivisionId(), saved.code(),
          saved.name(), saved.active(), saved.version() == null ? 0 : saved.version() + 1);
    });
    final ResultSet resultSet = mock(ResultSet.class);
    when(resultSet.getObject("id", UUID.class)).thenReturn(municipalityUuid);
    when(resultSet.getObject("administrative_division_id", UUID.class)).thenReturn(divisionUuid);
    when(resultSet.getString("code")).thenReturn("MAD");
    when(resultSet.getString("name")).thenReturn("Madrid");
    when(resultSet.getBoolean("active")).thenReturn(true);
    when(resultSet.getInt("version")).thenReturn(0);
    doAnswer(invocation -> {
      final RowMapper<MunicipalityEntity> rowMapper = invocation.getArgument(2);
      return java.util.List.of(rowMapper.mapRow(resultSet, 0));
    }).when(jdbc)
        .query(anyString(), any(MapSqlParameterSource.class), any(RowMapper.class));

    assertThat(adapter.findById(id).orElseThrow().version()).isZero();
    assertThat(adapter.existsByAdministrativeDivisionIdAndCode(divisionId, "MAD")).isTrue();
    assertThat(adapter.existsByAdministrativeDivisionIdAndCodeAndIdNot(divisionId, "MAD", id)).isTrue();
    final Municipality created = adapter.save(Municipality.create(
        id, divisionId, "MAD", "Madrid", true, java.time.Instant.now(), "test"));
    final Municipality updated = adapter.save(Municipality.restore(
        id, divisionId, "MAD", "Madrid", true, 2));
    assertThat(created.version()).isZero();
    assertThat(updated.version()).isEqualTo(2);
    final var page = adapter.findPage(
        new MunicipalityFilter(divisionUuid, "MAD", "Madrid", true),
        new PageCriteria(0, 10, "id", SortDirection.ASC));
    assertThat(page.data()).hasSize(1);
    assertThat(page.data().getFirst().id()).isEqualTo(id);
    assertThat(page.data().getFirst().version()).isZero();
    assertThat(page.totalElements()).isZero();
    adapter.delete(id);
    verify(repository).deleteById(municipalityUuid);
  }
}
