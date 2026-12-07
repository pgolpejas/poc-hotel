package com.masters.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SqlFilterTest {

  @Test
  void addsTrimmedExactAndContainsFiltersAndSkipsEmptyValues() {
    final SqlFilter filter = new SqlFilter();
    filter.exact("country_id", "countryId", " ES ");
    filter.exact("active", "active", true);
    filter.exact("name", "ignoredNull", null);
    filter.exact("code", "ignoredBlank", "  ");
    filter.contains("name", "name", " Mad ");
    filter.contains("code", "ignoredContains", " ");

    assertThat(filter.whereClause())
        .isEqualTo(" WHERE country_id = :countryId AND active = :active AND name ILIKE :name");
    assertThat(filter.parameters().getValue("countryId")).isEqualTo("ES");
    assertThat(filter.parameters().getValue("active")).isEqualTo(true);
    assertThat(filter.parameters().getValue("name")).isEqualTo("%Mad%");
    assertThat(filter.parameters().hasValue("ignoredNull")).isFalse();
    assertThat(filter.parameters().hasValue("ignoredBlank")).isFalse();
    assertThat(filter.parameters().hasValue("ignoredContains")).isFalse();
    assertThat(new SqlFilter().whereClause()).isEmpty();
  }
}
