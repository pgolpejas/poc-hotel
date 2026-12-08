package com.masters.infrastructure.repository.adapter;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

final class SqlFilter {

  private final List<String> clauses = new ArrayList<>();
  private final MapSqlParameterSource parameters = new MapSqlParameterSource();

  void exact(final String column, final String parameter, final Object value) {
    if (value == null || value instanceof String text && text.isBlank()) {
      return;
    }
    this.clauses.add(column + " = :" + parameter);
    this.parameters.addValue(parameter, value instanceof String text ? text.trim() : value);
  }

  void contains(final String column, final String parameter, final String value) {
    if (value == null || value.isBlank()) {
      return;
    }
    this.clauses.add(column + " ILIKE :" + parameter);
    this.parameters.addValue(parameter, "%" + value.trim() + "%");
  }

  String whereClause() {
    return this.clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", this.clauses);
  }

  MapSqlParameterSource parameters() {
    return this.parameters;
  }
}
