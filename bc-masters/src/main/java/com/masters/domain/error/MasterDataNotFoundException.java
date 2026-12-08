package com.masters.domain.error;

public class MasterDataNotFoundException extends RuntimeException {

  public MasterDataNotFoundException(final String entityType, final String id) {
    super(entityType + " not found: " + id);
  }
}
