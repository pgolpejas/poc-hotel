package com.hotel.core.domain.ddd;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Fluent validator collecting domain issues before raising a typed error.
 */
public final class DomainValidator {

  private final Function<List<String>, ? extends DomainError> errorFactory;
  private final List<String> issues = new ArrayList<>();

  private DomainValidator(final Function<List<String>, ? extends DomainError> errorFactory) {
    this.errorFactory = errorFactory;
  }

  public static DomainValidator valueObject(final String valueObjectName) {
    return new DomainValidator(validationIssues -> new InvalidValueObjectError(valueObjectName, validationIssues));
  }

  public static DomainValidator aggregate(final String aggregateName) {
    return aggregate(validationIssues -> new InvalidAggregateError(aggregateName, validationIssues));
  }

  public static DomainValidator aggregate(
      final Function<List<String>, ? extends DomainError> errorFactory) {
    return new DomainValidator(errorFactory);
  }

  /** Runs all the collected checks and throws with every issue found. */
  public void validate() {
    if (!this.issues.isEmpty()) {
      throw this.errorFactory.apply(List.copyOf(this.issues));
    }
  }

  public DomainValidator isRequired(final String field, final String value) {
    if (value == null || value.isBlank()) {
      this.issues.add(field + " can not be blank");
    }
    return this;
  }

  public DomainValidator notNull(final String field, final Object value) {
    if (value == null) {
      this.issues.add(field + " can not be null");
    }
    return this;
  }

  public DomainValidator maxSize(final String field, final String value, final int size) {
    if (value != null && value.length() > size) {
      this.issues.add(field + " can not be greater than " + size + " characters");
    }
    return this;
  }

  public DomainValidator nonNegative(final String field, final long value) {
    if (value < 0) {
      this.issues.add(field + " can not be negative");
    }
    return this;
  }

  public DomainValidator isTrue(final String message, final boolean condition) {
    if (!condition) {
      this.issues.add(message);
    }
    return this;
  }

  public java.util.List<String> issues() {
    return List.copyOf(this.issues);
  }
}
