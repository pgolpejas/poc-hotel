package com.reservation.domain.id.reservation;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Reservation status value object: optional, max 20 chars. */
public record ReservationStatus(String value) implements Serializable {

  public ReservationStatus {
    DomainValidator.valueObject("ReservationStatus").maxSize("status", value, 20).validate();
  }
}
