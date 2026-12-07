package com.reservation.domain.id.reservation;

import java.io.Serializable;
import java.time.LocalDate;

import com.hotel.core.domain.ddd.DomainValidator;

/** Reservation period value object: required, start must not be after end. */
public record ReservationDates(LocalDate start, LocalDate end) implements Serializable {

  public ReservationDates {
    DomainValidator.valueObject("ReservationDates")
        .notNull("start", start)
        .notNull("end", end)
        .isTrue("start can not be after end",
            start == null || end == null || !start.isAfter(end))
        .validate();
  }
}
