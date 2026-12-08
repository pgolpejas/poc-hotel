package com.masters.infrastructure.repository.adapter;

import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.repository.MunicipalityStore;
import com.masters.infrastructure.entity.MunicipalityEntity;
import com.masters.infrastructure.repository.MunicipalityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MunicipalityRepositoryAdapter implements MunicipalityStore {

	private static final String ADMINISTRATIVE_DIVISION_ID_COLUMN = "administrative_division_id";
	private static final String ACTIVE_COLUMN = "active";

	private static final Map<String, String> SORT_COLUMNS = Map.of("id", "id", "administrativeDivisionId",
			ADMINISTRATIVE_DIVISION_ID_COLUMN, "code", "code", "name", "name", ACTIVE_COLUMN, ACTIVE_COLUMN);

	private static final RowMapper<MunicipalityEntity> ROW_MAPPER = (resultSet, rowNumber) -> new MunicipalityEntity(
			resultSet.getObject("id", java.util.UUID.class),
			resultSet.getObject(ADMINISTRATIVE_DIVISION_ID_COLUMN, java.util.UUID.class),
			resultSet.getString("code"), resultSet.getString("name"),
			resultSet.getBoolean(ACTIVE_COLUMN), resultSet.getInt("version"));

	private final MunicipalityRepository repository;
	private final NamedParameterJdbcTemplate jdbcTemplate;

	@Override
	public Optional<Municipality> findById(final MunicipalityId id) {
		return this.repository.findById(id.value()).map(this::toAggregate);
	}

	@Override
	@SuppressWarnings("java:S2077")
	public PageResult<Municipality> findPage(final MunicipalityFilter filter, final PageCriteria page) {
		final SqlFilter sqlFilter = new SqlFilter();
		sqlFilter.exact(ADMINISTRATIVE_DIVISION_ID_COLUMN, "administrativeDivisionId",
				filter.administrativeDivisionId());
		sqlFilter.contains("code", "code", filter.code());
		sqlFilter.contains("name", "name", filter.name());
		sqlFilter.exact(ACTIVE_COLUMN, ACTIVE_COLUMN, filter.active());
		final MapSqlParameterSource pageParameters = SqlPageSupport.pageParameters(sqlFilter, page);
		final String where = sqlFilter.whereClause();
		final String orderBy = SqlPageSupport.orderBy(page, SORT_COLUMNS);
		final List<Municipality> data = this.jdbcTemplate
				.query("SELECT id, administrative_division_id, code, name, active, version " + "FROM municipality"
						+ where + orderBy + " LIMIT :limit OFFSET :offset", pageParameters, ROW_MAPPER)
				.stream().map(this::toAggregate).toList();
		final Long total = this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM municipality" + where,
				sqlFilter.parameters(), Long.class);
		return new PageResult<>(data, page.page(), page.size(), total == null ? 0 : total);
	}

	@Override
	public boolean existsByAdministrativeDivisionIdAndCode(final AdministrativeDivisionId divisionId,
			final String code) {
		return this.repository.existsByAdministrativeDivisionIdAndCode(divisionId.value(), code);
	}

	@Override
	public boolean existsByAdministrativeDivisionIdAndCodeAndIdNot(final AdministrativeDivisionId divisionId,
			final String code, final MunicipalityId id) {
		return this.repository.existsByAdministrativeDivisionIdAndCodeAndIdNot(divisionId.value(), code, id.value());
	}

	@Override
	public Municipality save(final Municipality municipality) {
		return this.toAggregate(this.repository.save(new MunicipalityEntity(municipality.id().value(),
				municipality.administrativeDivisionId().value(), municipality.code(), municipality.name(),
				municipality.active(), this.versionForSave(municipality.version()))));
	}

	@Override
	public void delete(final MunicipalityId id) {
		this.repository.deleteById(id.value());
	}

	private Municipality toAggregate(final MunicipalityEntity entity) {
		return Municipality.restore(new MunicipalityId(entity.id()),
				new AdministrativeDivisionId(entity.administrativeDivisionId()), entity.code(), entity.name(),
				entity.active(), entity.version() == null ? 0 : entity.version());
	}

	private Integer versionForSave(final int aggregateVersion) {
		return aggregateVersion == 0 ? null : aggregateVersion - 1;
	}
}
