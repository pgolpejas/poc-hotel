package com.masters.domain.query;

import java.util.List;

public record PageResult<T>(List<T> data, int page, int size, long totalElements) {

  public PageResult {
    data = List.copyOf(data);
  }

  public int totalPages() {
    return this.totalElements == 0 ? 0 : (int) ((this.totalElements + this.size - 1) / this.size);
  }
}
