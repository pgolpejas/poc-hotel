package com.masters.infrastructure.repository.adapter;

import com.masters.domain.error.InvalidMasterDataException;
import com.masters.domain.query.PageCriteria;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

final class SqlPageSupport {

  private SqlPageSupport() {
  }

  static String orderBy(final PageCriteria page, final Map<String, String> allowedColumns) {
    final String column = allowedColumns.get(page.sortBy());
    if (column == null) {
      throw new InvalidMasterDataException("Unsupported sortBy field: " + page.sortBy());
    }
    return " ORDER BY " + column + " " + page.direction().name();
  }

  static MapSqlParameterSource pageParameters(final SqlFilter filter, final PageCriteria page) {
    return new MapSqlParameterSource()
        .addValues(filter.parameters().getValues())
        .addValue("limit", page.size())
        .addValue("offset", page.offset());
  }
}
