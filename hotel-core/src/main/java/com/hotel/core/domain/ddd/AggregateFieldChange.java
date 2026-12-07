package com.hotel.core.domain.ddd;

public record AggregateFieldChange(String field, String oldValue, String newValue) {

  public static AggregateFieldChange of(final String field, final Object oldValue, final Object newValue) {
    return new AggregateFieldChange(field, valueOf(oldValue), valueOf(newValue));
  }

  private static String valueOf(final Object value) {
    return value == null ? null : value.toString();
  }
}
