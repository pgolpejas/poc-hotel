package com.hotel.domain.id.room;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Room number value object: required, max 5 chars. */
public record RoomNumber(String value) implements Serializable {

  public RoomNumber {
    DomainValidator.valueObject("RoomNumber")
        .isRequired("roomNumber", value)
        .maxSize("roomNumber", value, 5)
        .validate();
  }
}
