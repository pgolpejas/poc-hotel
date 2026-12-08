package com.hotel.domain.error;

import java.util.List;

import com.hotel.core.domain.ddd.DomainError;

/** Typed invalid state of the Hotel aggregate, carrying every issue found. */
public final class InvalidHotelError extends DomainError {

  public InvalidHotelError(final List<String> issues) {
    super("Hotel", issues);
  }
}
