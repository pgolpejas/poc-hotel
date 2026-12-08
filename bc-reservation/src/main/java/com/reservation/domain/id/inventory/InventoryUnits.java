package com.reservation.domain.id.inventory;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Long units value object (inventory totals): non negative. */
public record InventoryUnits(long value) implements Serializable {

  public InventoryUnits {
    DomainValidator.valueObject("InventoryUnits").nonNegative("units", value).validate();
  }
}
