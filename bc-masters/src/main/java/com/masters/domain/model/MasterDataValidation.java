package com.masters.domain.model;

import com.masters.domain.error.InvalidMasterDataException;

final class MasterDataValidation {

  private MasterDataValidation() {
  }

  static String requiredText(final String value, final String field, final int maxLength) {
    if (value == null || value.isBlank()) {
      throw new InvalidMasterDataException(field + " must not be blank");
    }
    final String normalized = value.trim();
    if (normalized.length() > maxLength) {
      throw new InvalidMasterDataException(field + " must be at most " + maxLength + " characters");
    }
    return normalized;
  }

  static int positive(final int value, final String field) {
    if (value <= 0) {
      throw new InvalidMasterDataException(field + " must be greater than zero");
    }
    return value;
  }

  static int nonNegative(final int value, final String field) {
    if (value < 0) {
      throw new InvalidMasterDataException(field + " must not be negative");
    }
    return value;
  }
}
