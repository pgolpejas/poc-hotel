package com.hotel.infrastructure.repository;

import java.util.List;

import com.hotel.core.domain.exception.CustomValidationException;
import com.hotel.domain.repository.HotelAddressMasterDataValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MasterDataProjectionStore implements HotelAddressMasterDataValidator {

  private static final String COUNTRY_TABLE = "master_country_projection";
  private static final String DIVISION_TABLE = "master_administrative_division_projection";
  private static final String MUNICIPALITY_TABLE = "master_municipality_projection";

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
    final String countryId = this.requireMatch(COUNTRY_TABLE,
        "id", country, "iso_alpha3", "name", null, null, "country");
    final String divisionId = this.requireMatch(DIVISION_TABLE,
        "id", state, "code", "name", "country_id", countryId, "state");
    this.requireMatch(MUNICIPALITY_TABLE,
        "id", city, "code", "name", "administrative_division_id", divisionId, "city");
  }

  private String requireMatch(final String table, final String idColumn, final String value,
      final String codeColumn, final String nameColumn, final String parentColumn, final String parentId,
      final String field) {
    if (value == null || value.isBlank()) {
      throw new CustomValidationException(
          String.format("%s must reference an active master-data record", field));
    }

    final String parentCondition = parentColumn == null ? "" : "AND " + parentColumn + " = ? ";
    final String sql = "SELECT " + idColumn + " FROM " + table + " WHERE active = TRUE "
        + "AND (lower(trim(" + idColumn + ")) = lower(trim(?)) "
        + "OR lower(trim(" + codeColumn + ")) = lower(trim(?)) "
        + "OR lower(trim(" + nameColumn + ")) = lower(trim(?))) "
        + parentCondition + "ORDER BY " + idColumn + " LIMIT 1";
    final List<String> matches = parentColumn == null
        ? this.jdbcTemplate.query(sql, (resultSet, rowNum) -> resultSet.getString(1), value, value, value)
        : this.jdbcTemplate.query(sql, (resultSet, rowNum) -> resultSet.getString(1),
            value, value, value, parentId);

    if (matches.isEmpty()) {
      throw new CustomValidationException(
          String.format("%s '%s' does not identify an active master-data record", field, value));
    }
    return matches.getFirst();
  }
}
