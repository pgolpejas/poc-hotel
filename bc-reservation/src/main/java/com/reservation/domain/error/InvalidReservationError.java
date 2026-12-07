package com.reservation.domain.error;

import java.util.List;

import com.hotel.core.domain.ddd.InvalidDomainError;

/** Typed invalid state of the Reservation aggregate. */
public final class InvalidReservationError extends InvalidDomainError {

  public InvalidReservationError(final List<String> issues) {
    super("Reservation", issues);
  }
}
