package com.masters.infrastructure.controller;

import java.util.List;

public record PageResponse<T>(List<T> data, PageMetadata pagination) {

  public PageResponse {
    data = List.copyOf(data);
  }
}
