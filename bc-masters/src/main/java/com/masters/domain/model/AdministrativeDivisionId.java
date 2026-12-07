package com.masters.domain.model;

import com.masters.domain.error.InvalidMasterDataException;
import java.util.UUID;

public record AdministrativeDivisionId(UUID value) {

  public AdministrativeDivisionId {
    if (value == null) {
      throw new InvalidMasterDataException("Administrative division ID must not be null");
    }
  }
}
