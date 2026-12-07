package com.hotel.core.domain.ddd;

import java.io.Serial;
import java.util.List;

/** Generic invalid aggregate state raised by {@link DomainValidator}. */
public final class InvalidAggregateError extends InvalidDomainError {

  @Serial
  private static final long serialVersionUID = 1122334455667788L;

  public InvalidAggregateError(final String aggregateName, final List<String> issues) {
    super(aggregateName, issues);
  }
}
