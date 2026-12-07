package com.masters.domain.model;

import com.masters.domain.error.InvalidMasterDataException;
import java.util.UUID;

public record MunicipalityId(UUID value) {

  public MunicipalityId {
    if (value == null) {
      throw new InvalidMasterDataException("Municipality ID must not be null");
    }
  }
}
