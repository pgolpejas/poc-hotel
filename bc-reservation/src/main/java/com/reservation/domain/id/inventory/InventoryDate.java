package com.reservation.domain.id.inventory;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** Inventory date value object: required. */
public record InventoryDate(LocalDate value) implements Serializable {

  public InventoryDate {
    Objects.requireNonNull(value, "roomTypeInventoryDate can not be null");
  }
}
