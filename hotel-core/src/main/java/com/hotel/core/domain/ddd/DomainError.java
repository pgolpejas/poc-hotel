package com.hotel.core.domain.ddd;

import java.io.Serial;

/** Base class for every domain-level error. */
public class DomainError extends RuntimeException {

  @Serial
  private static final long serialVersionUID = 758479981323467467L;

  public DomainError(final String message) {
    super(message);
  }

  public DomainError(final String message, final Throwable cause) {
    super(message, cause);
  }
}
