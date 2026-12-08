package com.masters.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.masters.domain.error.InvalidMasterDataException;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.SortDirection;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SqlPageSupportTest {

  @Test
  void buildsWhitelistedSortAndPageParameters() {
    final PageCriteria criteria = new PageCriteria(2, 25, "name", SortDirection.DESC);
    final SqlFilter filter = new SqlFilter();
    filter.exact("active", "active", true);

    assertThat(SqlPageSupport.orderBy(criteria, Map.of("name", "country_name")))
        .isEqualTo(" ORDER BY country_name DESC");
    assertThat(SqlPageSupport.pageParameters(filter, criteria).getValue("active")).isEqualTo(true);
    assertThat(SqlPageSupport.pageParameters(filter, criteria).getValue("limit")).isEqualTo(25);
    assertThat(SqlPageSupport.pageParameters(filter, criteria).getValue("offset")).isEqualTo(50L);
  }

  @Test
  void rejectsSortColumnsOutsideTheWhitelist() {
    final PageCriteria criteria = new PageCriteria(0, 10, "name; drop table country", SortDirection.ASC);
    final Map<String, String> allowedColumns = Map.of("name", "country_name");

    assertThatThrownBy(() -> SqlPageSupport.orderBy(criteria, allowedColumns))
        .isInstanceOf(InvalidMasterDataException.class);
  }
}
