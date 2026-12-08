package com.masters.domain.model;

import com.masters.domain.error.InvalidMasterDataException;

public record CountryId(String value) {

  public CountryId {
    if (value == null || !value.matches("[A-Z]{2}")) {
      throw new InvalidMasterDataException("Country ID must be an uppercase ISO alpha-2 code");
    }
  }
}
