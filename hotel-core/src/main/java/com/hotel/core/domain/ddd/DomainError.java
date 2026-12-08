package com.hotel.core.domain.ddd;

import java.io.Serial;
import java.util.List;

/** Base class for every domain-level error. */
public class DomainError extends RuntimeException {

  @Serial
  private static final long serialVersionUID = 758479981323467467L;

  private final transient List<String> issues;

  public DomainError(final String message) {
    super(message);
    this.issues = List.of();
  }

  public DomainError(final String message, final Throwable cause) {
    super(message, cause);
    this.issues = List.of();
  }

  protected DomainError(final String domainObjectName, final List<String> issues) {
    super(domainObjectName + " invalid: " + String.join("; ", issues));
    this.issues = List.copyOf(issues);
  }

  public List<String> issues() {
    return this.issues;
  }
}
