package com.masters.infrastructure.repository.adapter;

import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.CountryId;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.repository.AdministrativeDivisionStore;
import com.masters.infrastructure.entity.AdministrativeDivisionEntity;
import com.masters.infrastructure.repository.AdministrativeDivisionRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdministrativeDivisionRepositoryAdapter implements AdministrativeDivisionStore {

  private static final String COUNTRY_ID_COLUMN = "country_id";
  private static final String DIVISION_LEVEL_COLUMN = "division_level";
  private static final String ACTIVE_COLUMN = "active";

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "id", "id",
      "countryId", COUNTRY_ID_COLUMN,
      "code", "code",
      "name", "name",
      "divisionLevel", DIVISION_LEVEL_COLUMN,
      ACTIVE_COLUMN, ACTIVE_COLUMN);

  private static final RowMapper<AdministrativeDivisionEntity> ROW_MAPPER = (resultSet, rowNumber) ->
      new AdministrativeDivisionEntity(resultSet.getObject("id", java.util.UUID.class),
          resultSet.getString(COUNTRY_ID_COLUMN), resultSet.getString("code"), resultSet.getString("name"),
          resultSet.getInt(DIVISION_LEVEL_COLUMN), resultSet.getBoolean(ACTIVE_COLUMN),
          resultSet.getInt("version"));

  private final AdministrativeDivisionRepository repository;
  private final NamedParameterJdbcTemplate jdbcTemplate;

  @Override
  public Optional<AdministrativeDivision> findById(final AdministrativeDivisionId id) {
    return this.repository.findById(id.value()).map(this::toAggregate);
  }

  @Override
  @SuppressWarnings("java:S2077")
  public PageResult<AdministrativeDivision> findPage(
      final AdministrativeDivisionFilter filter, final PageCriteria page) {
    final SqlFilter sqlFilter = new SqlFilter();
    sqlFilter.exact(COUNTRY_ID_COLUMN, "countryId", filter.countryId());
    sqlFilter.contains("code", "code", filter.code());
    sqlFilter.contains("name", "name", filter.name());
    sqlFilter.exact(DIVISION_LEVEL_COLUMN, "divisionLevel", filter.divisionLevel());
    sqlFilter.exact(ACTIVE_COLUMN, ACTIVE_COLUMN, filter.active());
    final MapSqlParameterSource pageParameters = SqlPageSupport.pageParameters(sqlFilter, page);
    final String where = sqlFilter.whereClause();
    final String orderBy = SqlPageSupport.orderBy(page, SORT_COLUMNS);
    final List<AdministrativeDivision> data = this.jdbcTemplate.query(
        "SELECT id, country_id, code, name, division_level, active, version "
            + "FROM administrative_division" + where + orderBy + " LIMIT :limit OFFSET :offset",
        pageParameters, ROW_MAPPER).stream().map(this::toAggregate).toList();
    final Long total = this.jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM administrative_division" + where, sqlFilter.parameters(), Long.class);
    return new PageResult<>(data, page.page(), page.size(), total == null ? 0 : total);
  }

  @Override
  public boolean existsByCountryIdAndCode(final CountryId countryId, final String code) {
    return this.repository.existsByCountryIdAndCode(countryId.value(), code);
  }

  @Override
  public boolean existsByCountryIdAndCodeAndIdNot(final CountryId countryId, final String code,
      final AdministrativeDivisionId id) {
    return this.repository.existsByCountryIdAndCodeAndIdNot(countryId.value(), code, id.value());
  }

  @Override
  public AdministrativeDivision save(final AdministrativeDivision division) {
    return this.toAggregate(this.repository.save(new AdministrativeDivisionEntity(
        division.id().value(), division.countryId().value(), division.code(), division.name(),
        division.divisionLevel(), division.active(), this.versionForSave(division.version()))));
  }

  @Override
  public void delete(final AdministrativeDivisionId id) {
    this.repository.deleteById(id.value());
  }

  private AdministrativeDivision toAggregate(final AdministrativeDivisionEntity entity) {
    return AdministrativeDivision.restore(new AdministrativeDivisionId(entity.id()),
        new CountryId(entity.countryId()), entity.code(), entity.name(), entity.divisionLevel(),
        entity.active(), entity.version() == null ? 0 : entity.version());
  }

  private Integer versionForSave(final int aggregateVersion) {
    return aggregateVersion == 0 ? null : aggregateVersion - 1;
  }
}
