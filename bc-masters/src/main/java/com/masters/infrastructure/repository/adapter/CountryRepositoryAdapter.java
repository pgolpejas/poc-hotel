package com.masters.infrastructure.repository.adapter;

import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.repository.CountryStore;
import com.masters.infrastructure.entity.CountryEntity;
import com.masters.infrastructure.repository.CountryRepository;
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
public class CountryRepositoryAdapter implements CountryStore {

  private static final String ISO_ALPHA2_COLUMN = "iso_alpha2";
  private static final String ISO_ALPHA3_COLUMN = "iso_alpha3";
  private static final String ACTIVE_COLUMN = "active";

  private static final Map<String, String> SORT_COLUMNS = Map.of(
      "isoAlpha2", ISO_ALPHA2_COLUMN,
      "isoAlpha3", ISO_ALPHA3_COLUMN,
      "name", "name",
      ACTIVE_COLUMN, ACTIVE_COLUMN);

  private static final RowMapper<CountryEntity> ROW_MAPPER = (resultSet, rowNumber) ->
      new CountryEntity(resultSet.getString(ISO_ALPHA2_COLUMN), resultSet.getString(ISO_ALPHA3_COLUMN),
          resultSet.getString("name"), resultSet.getBoolean(ACTIVE_COLUMN), resultSet.getInt("version"));

  private final CountryRepository repository;
  private final NamedParameterJdbcTemplate jdbcTemplate;

  @Override
  public Optional<Country> findById(final CountryId id) {
    return this.repository.findById(id.value()).map(this::toAggregate);
  }

  @Override
  @SuppressWarnings("java:S2077")
  public PageResult<Country> findPage(final CountryFilter filter, final PageCriteria page) {
    final SqlFilter sqlFilter = new SqlFilter();
    sqlFilter.exact(ISO_ALPHA2_COLUMN, "isoAlpha2", filter.isoAlpha2());
    sqlFilter.exact(ISO_ALPHA3_COLUMN, "isoAlpha3", filter.isoAlpha3());
    sqlFilter.contains("name", "name", filter.name());
    sqlFilter.exact(ACTIVE_COLUMN, ACTIVE_COLUMN, filter.active());
    final MapSqlParameterSource pageParameters = SqlPageSupport.pageParameters(sqlFilter, page);
    final String where = sqlFilter.whereClause();
    final String orderBy = SqlPageSupport.orderBy(page, SORT_COLUMNS);
    final List<Country> data = this.jdbcTemplate.query(
        "SELECT iso_alpha2, iso_alpha3, name, active, version FROM country" + where + orderBy
            + " LIMIT :limit OFFSET :offset",
        pageParameters, ROW_MAPPER).stream().map(this::toAggregate).toList();
    final Long total = this.jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM country" + where, sqlFilter.parameters(), Long.class);
    return new PageResult<>(data, page.page(), page.size(), total == null ? 0 : total);
  }

  @Override
  public boolean existsByIsoAlpha3(final String isoAlpha3) {
    return this.repository.existsByIsoAlpha3(isoAlpha3);
  }

  @Override
  public boolean existsByIsoAlpha3AndIdNot(final String isoAlpha3, final CountryId id) {
    return this.repository.existsByIsoAlpha3AndIsoAlpha2Not(isoAlpha3, id.value());
  }

  @Override
  public Country save(final Country country) {
    return this.toAggregate(this.repository.save(new CountryEntity(country.id().value(),
        country.isoAlpha3(), country.name(), country.active(), this.versionForSave(country.version()))));
  }

  @Override
  public void delete(final CountryId id) {
    this.repository.deleteById(id.value());
  }

  private Country toAggregate(final CountryEntity entity) {
    return Country.restore(new CountryId(entity.isoAlpha2()), entity.isoAlpha3(), entity.name(),
        entity.active(), entity.version() == null ? 0 : entity.version());
  }

  private Integer versionForSave(final int aggregateVersion) {
    return aggregateVersion == 0 ? null : aggregateVersion - 1;
  }
}
