package com.masters.domain.query;

import com.masters.domain.error.InvalidMasterDataException;
import java.util.Objects;

public record PageCriteria(int page, int size, String sortBy, SortDirection direction) {

  public PageCriteria {
    if (page < 0) {
      throw new InvalidMasterDataException("page must not be negative");
    }
    if (size < 1 || size > 100) {
      throw new InvalidMasterDataException("size must be between 1 and 100");
    }
    if (sortBy == null || sortBy.isBlank()) {
      throw new InvalidMasterDataException("sortBy must not be blank");
    }
    sortBy = sortBy.trim();
    Objects.requireNonNull(direction, "direction must not be null");
  }

  public long offset() {
    return (long) this.page * this.size;
  }
}
