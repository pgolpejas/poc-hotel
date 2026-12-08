package com.reservation.domain.id.reservation;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import com.hotel.core.domain.ddd.AggregateRootId;

/** Typed identity of the ReservationId aggregate. */
public record ReservationId(UUID value) implements AggregateRootId<UUID>, Serializable {

  public ReservationId {
    Objects.requireNonNull(value, "ReservationId can not be null");
  }
}
