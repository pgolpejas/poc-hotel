package com.masters.domain.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PageResultTest {

  @Test
  void calculatesPageCountAndCopiesResultData() {
    final List<String> data = new ArrayList<>(List.of("ES", "FR"));
    final PageResult<String> result = new PageResult<>(data, 0, 2, 5);
    data.add("IT");

    assertThat(result.data()).containsExactly("ES", "FR");
    assertThat(result.totalPages()).isEqualTo(3);
    assertThat(new PageResult<>(List.of(), 0, 10, 0).totalPages()).isZero();
  }
}
