package com.hotel.domain.id.hotel;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Optimistic version of the Hotel aggregate starting at 0. */
public record HotelVersion(int value) implements Serializable {

  private static final int MAX = 1_000_000;

  public HotelVersion {
    DomainValidator.valueObject("HotelVersion").nonNegative("version", value).validate();
  }

  public static HotelVersion initial() {
    return new HotelVersion(0);
  }

  public HotelVersion next() {
    if (this.value >= MAX) {
      throw new com.hotel.core.domain.ddd.DomainError("HotelVersion overflow: version " + this.value + " can not be incremented");
    }
    return new HotelVersion(this.value + 1);
  }
}
