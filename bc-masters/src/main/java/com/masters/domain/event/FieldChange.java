package com.masters.domain.event;

import java.io.Serializable;

public record FieldChange(String field, String oldValue, String newValue) implements Serializable {

  public static FieldChange of(final String field, final Object oldValue, final Object newValue) {
    return new FieldChange(field, text(oldValue), text(newValue));
  }

  private static String text(final Object value) {
    return value == null ? null : value.toString();
  }
}
