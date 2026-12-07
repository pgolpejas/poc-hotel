package com.hotel.core.domain.ddd;

import java.io.Serial;
import java.util.List;

/**
 * Domain error raised when an aggregate is built or transitioned with invalid
 * data. Carries every issue found so the HTTP layer can answer 422 with the
 * list.
 */
public abstract class InvalidDomainError extends DomainError {

  @Serial
  private static final long serialVersionUID = 758479981323467468L;

  private final transient List<String> issues;

  protected InvalidDomainError(final String domainObjectName, final List<String> issues) {
    super(domainObjectName + " invalid: " + String.join("; ", issues));
    this.issues = List.copyOf(issues);
  }

  public List<String> issues() {
    return this.issues;
  }
}
