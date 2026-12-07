package com.hotel.core.domain.ddd;

import java.io.Serial;
import java.util.List;

/** Invalid state of a value object, carrying every issue found. */
public final class InvalidValueObjectError extends InvalidDomainError {

  @Serial
  private static final long serialVersionUID = 1L;

  public InvalidValueObjectError(final String valueObjectName, final List<String> issues) {
    super(valueObjectName, issues);
  }
}
