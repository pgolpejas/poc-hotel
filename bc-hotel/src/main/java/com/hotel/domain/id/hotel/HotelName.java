package com.hotel.domain.id.hotel;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Hotel name value object: required, max 100 chars. */
public record HotelName(String value) implements Serializable {

  public HotelName {
    DomainValidator.valueObject("HotelName")
        .isRequired("name", value)
        .maxSize("name", value, 100)
        .validate();
  }
}
