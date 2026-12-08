package com.reservation.domain.id.reservation;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import com.hotel.core.domain.ddd.AggregateRootId;

/** Reference to the parent Hotel from the Reservation context. */
public record HotelRefId(UUID value) implements AggregateRootId<UUID>, Serializable {

  public HotelRefId {
    Objects.requireNonNull(value, "hotelId can not be null");
  }
}
