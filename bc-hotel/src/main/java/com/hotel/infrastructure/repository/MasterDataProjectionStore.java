package com.hotel.infrastructure.repository;

import java.util.List;
import java.util.function.Supplier;

import com.hotel.core.domain.exception.CustomValidationException;
import com.hotel.domain.repository.HotelAddressMasterDataValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MasterDataProjectionStore implements HotelAddressMasterDataValidator {

  private static final String COUNTRY_MATCH_SQL = """
      SELECT id FROM master_country_projection WHERE active = TRUE
        AND (lower(trim(id)) = lower(trim(?))
          OR lower(trim(iso_alpha3)) = lower(trim(?))
          OR lower(trim(name)) = lower(trim(?)))
      ORDER BY id LIMIT 1
      """;
  private static final String DIVISION_MATCH_SQL = """
      SELECT id FROM master_administrative_division_projection WHERE active = TRUE
        AND (lower(trim(id::text)) = lower(trim(?))
          OR lower(trim(code)) = lower(trim(?))
          OR lower(trim(name)) = lower(trim(?)))
        AND country_id = ?
      ORDER BY id LIMIT 1
      """;
  private static final String MUNICIPALITY_MATCH_SQL = """
      SELECT id FROM master_municipality_projection WHERE active = TRUE
        AND (lower(trim(id::text)) = lower(trim(?))
          OR lower(trim(code)) = lower(trim(?))
          OR lower(trim(name)) = lower(trim(?)))
        AND administrative_division_id = ?
      ORDER BY id LIMIT 1
      """;
  private static final RowMapper<String> ID_ROW_MAPPER = (resultSet, rowNum) -> resultSet.getString(1);

  private final JdbcTemplate jdbcTemplate;

  public void saveCountry(final String id, final String isoAlpha3, final String name,
      final boolean active, final int version) {
    this.jdbcTemplate.update("""
        INSERT INTO master_country_projection (id, iso_alpha3, name, active, version)
        VALUES (?, ?, ?, ?, ?)
        ON CONFLICT (id) DO UPDATE SET
          iso_alpha3 = EXCLUDED.iso_alpha3,
          name = EXCLUDED.name,
          active = EXCLUDED.active,
          version = EXCLUDED.version
        WHERE master_country_projection.version <= EXCLUDED.version
        """, id, isoAlpha3, name, active, version);
  }

  public void deleteCountry(final String id, final int version) {
    this.jdbcTemplate.update(
        "DELETE FROM master_country_projection WHERE id = ? AND version <= ?", id, version);
  }

  public void saveAdministrativeDivision(final String id, final String countryId, final String code,
      final String name, final int divisionLevel, final boolean active, final int version) {
    this.jdbcTemplate.update("""
        INSERT INTO master_administrative_division_projection
          (id, country_id, code, name, division_level, active, version)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (id) DO UPDATE SET
          country_id = EXCLUDED.country_id,
          code = EXCLUDED.code,
          name = EXCLUDED.name,
          division_level = EXCLUDED.division_level,
          active = EXCLUDED.active,
          version = EXCLUDED.version
        WHERE master_administrative_division_projection.version <= EXCLUDED.version
        """, id, countryId, code, name, divisionLevel, active, version);
  }

  public void deleteAdministrativeDivision(final String id, final int version) {
    this.jdbcTemplate.update(
        "DELETE FROM master_administrative_division_projection WHERE id = ? AND version <= ?", id, version);
  }

  public void saveMunicipality(final String id, final String administrativeDivisionId, final String code,
      final String name, final boolean active, final int version) {
    this.jdbcTemplate.update("""
        INSERT INTO master_municipality_projection
          (id, administrative_division_id, code, name, active, version)
        VALUES (?, ?, ?, ?, ?, ?)
        ON CONFLICT (id) DO UPDATE SET
          administrative_division_id = EXCLUDED.administrative_division_id,
          code = EXCLUDED.code,
          name = EXCLUDED.name,
          active = EXCLUDED.active,
          version = EXCLUDED.version
        WHERE master_municipality_projection.version <= EXCLUDED.version
        """, id, administrativeDivisionId, code, name, active, version);
  }

  public void deleteMunicipality(final String id, final int version) {
    this.jdbcTemplate.update(
        "DELETE FROM master_municipality_projection WHERE id = ? AND version <= ?", id, version);
  }

  @Override
  public void validate(final String country, final String state, final String city) {
    final String countryId = this.requireMatch("country", country, () -> this.jdbcTemplate.query(
        COUNTRY_MATCH_SQL, ID_ROW_MAPPER, country, country, country));
    final String divisionId = this.requireMatch("state", state, () -> this.jdbcTemplate.query(
        DIVISION_MATCH_SQL, ID_ROW_MAPPER, state, state, state, countryId));
    this.requireMatch("city", city, () -> this.jdbcTemplate.query(
        MUNICIPALITY_MATCH_SQL, ID_ROW_MAPPER, city, city, city, divisionId));
  }

  private String requireMatch(final String field, final String value, final Supplier<List<String>> query) {
    if (value == null || value.isBlank()) {
      throw new CustomValidationException(
          String.format("%s must reference an active master-data record", field));
    }

    final List<String> matches = query.get();
    if (matches.isEmpty()) {
      throw new CustomValidationException(
          String.format("%s '%s' does not identify an active master-data record", field, value));
    }
    return matches.getFirst();
  }
}
