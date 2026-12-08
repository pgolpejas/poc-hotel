package com.reservation.domain.error;

import java.util.List;

import com.hotel.core.domain.ddd.DomainError;

/** Typed invalid state of the Reservation aggregate. */
public final class InvalidReservationError extends DomainError {

  public InvalidReservationError(final List<String> issues) {
    super("Reservation", issues);
  }
}
