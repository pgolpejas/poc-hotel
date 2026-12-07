package com.hotel.domain.id.hotel;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Hotel address value object (street + city + state + country + postalCode). */
public record Address(String street, String city, String state, String country, String postalCode)
    implements Serializable {

  public Address {
    DomainValidator.valueObject("Address")
        .isRequired("street", street)
        .maxSize("street", street, 200)
        .isRequired("city", city)
        .maxSize("city", city, 100)
        .isRequired("state", state)
        .maxSize("state", state, 100)
        .isRequired("country", country)
        .maxSize("country", country, 100)
        .maxSize("postalCode", postalCode, 10)
        .validate();
  }

  public String street() {
    return this.street;
  }
}
