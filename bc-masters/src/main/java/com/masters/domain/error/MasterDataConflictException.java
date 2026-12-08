package com.masters.domain.error;

public class MasterDataConflictException extends RuntimeException {

  public MasterDataConflictException(final String message) {
    super(message);
  }
}
