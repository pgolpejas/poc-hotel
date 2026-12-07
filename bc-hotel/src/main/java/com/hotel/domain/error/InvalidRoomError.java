package com.hotel.domain.error;

import java.util.List;

import com.hotel.core.domain.ddd.InvalidDomainError;

/** Typed invalid state of the Room aggregate, carrying every issue found. */
public final class InvalidRoomError extends InvalidDomainError {

  public InvalidRoomError(final List<String> issues) {
    super("Room", issues);
  }
}
