package com.masters.domain.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.masters.domain.error.InvalidMasterDataException;
import org.junit.jupiter.api.Test;

class PageCriteriaTest {

  @Test
  void trimsSortFieldAndCalculatesLongOffset() {
    final PageCriteria page = new PageCriteria(12, 10, " name ", SortDirection.DESC);

    assertThat(page.sortBy()).isEqualTo("name");
    assertThat(page.offset()).isEqualTo(120L);
  }

  @Test
  void rejectsInvalidPageSizeSortFieldAndDirection() {
    assertThatThrownBy(() -> new PageCriteria(-1, 10, "name", SortDirection.ASC))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new PageCriteria(0, 0, "name", SortDirection.ASC))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new PageCriteria(0, 101, "name", SortDirection.ASC))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new PageCriteria(0, 10, " ", SortDirection.ASC))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new PageCriteria(0, 10, "name", null))
        .isInstanceOf(NullPointerException.class);
  }
}
