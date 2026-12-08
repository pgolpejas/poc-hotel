package com.hotel.domain.error;

import java.util.List;

import com.hotel.core.domain.ddd.DomainError;

/** Typed invalid state of the Room aggregate, carrying every issue found. */
public final class InvalidRoomError extends DomainError {

  public InvalidRoomError(final List<String> issues) {
    super("Room", issues);
  }
}
