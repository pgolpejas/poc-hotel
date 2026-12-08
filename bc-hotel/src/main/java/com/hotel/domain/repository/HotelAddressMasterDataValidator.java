package com.hotel.domain.repository;

public interface HotelAddressMasterDataValidator {

  void validate(String country, String state, String city);
}
