package com.hotel.utils;

import org.springframework.jdbc.core.JdbcTemplate;

public final class MasterDataFixtures {

  private static final String MADRID_DIVISION_ID = "d17a97f6-7fa0-4301-b498-128d78860828";
  private static final String CATALONIA_DIVISION_ID = "d18a97f6-7fa0-4301-b498-128d78860828";

  private MasterDataFixtures() {
  }

  public static void seed(final JdbcTemplate jdbcTemplate) {
    jdbcTemplate.update("""
        INSERT INTO master_country_projection (id, iso_alpha3, name, active, version)
        VALUES ('ES', 'ESP', 'Spain', TRUE, 0)
        ON CONFLICT (id) DO UPDATE SET iso_alpha3 = EXCLUDED.iso_alpha3,
          name = EXCLUDED.name, active = EXCLUDED.active, version = EXCLUDED.version
        """);
    jdbcTemplate.update("""
        INSERT INTO master_administrative_division_projection
          (id, country_id, code, name, division_level, active, version)
        VALUES ('%s', 'ES', 'MD', 'Madrid', 1, TRUE, 0),
               ('%s', 'ES', 'CT', 'Catalonia', 1, TRUE, 0)
        ON CONFLICT (id) DO UPDATE SET country_id = EXCLUDED.country_id, code = EXCLUDED.code,
          name = EXCLUDED.name, division_level = EXCLUDED.division_level,
          active = EXCLUDED.active, version = EXCLUDED.version
        """.formatted(MADRID_DIVISION_ID, CATALONIA_DIVISION_ID));
    jdbcTemplate.update("""
        INSERT INTO master_municipality_projection
          (id, administrative_division_id, code, name, active, version)
        VALUES ('d27a97f6-7fa0-4301-b498-128d78860828', '%s', 'MAD', 'Madrid', TRUE, 0),
               ('d28a97f6-7fa0-4301-b498-128d78860828', '%s', 'BCN', 'Barcelona', TRUE, 0)
        ON CONFLICT (id) DO UPDATE SET administrative_division_id = EXCLUDED.administrative_division_id,
          code = EXCLUDED.code, name = EXCLUDED.name,
          active = EXCLUDED.active, version = EXCLUDED.version
        """.formatted(MADRID_DIVISION_ID, CATALONIA_DIVISION_ID));
  }
}
