package com.reservation.domain.repository;

import java.util.Set;

public interface HotelCountryFilterValidator {

  void validate(Set<String> countries);
}
