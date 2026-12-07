package com.masters.domain.error;

public class InvalidMasterDataException extends RuntimeException {

  public InvalidMasterDataException(final String message) {
    super(message);
  }
}
