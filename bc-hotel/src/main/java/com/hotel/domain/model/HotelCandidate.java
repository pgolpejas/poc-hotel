package com.hotel.domain.model;

import java.util.UUID;

import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.hotel.HotelName;

/**
 * Intention record carrying the raw data to build a Hotel via the aggregate
 * factories. Produced by the REST layer (DTO -> candidate), never persisted:
 * it exists so MapStruct can construct a value carrier without exposing the
 * aggregate constructor.
 */
public record HotelCandidate(UUID id, String name, String address, String city, String state,
    String country, String postalCode) {

  public HotelId hotelId() {
    return new HotelId(this.id);
  }

  public HotelName hotelName() {
    return new HotelName(this.name);
  }

  public com.hotel.domain.id.hotel.Address addressVo() {
    return new com.hotel.domain.id.hotel.Address(this.address, this.city, this.state, this.country,
        this.postalCode);
  }
}
