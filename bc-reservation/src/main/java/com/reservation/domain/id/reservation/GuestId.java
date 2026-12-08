package com.reservation.domain.id.reservation;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import com.hotel.core.domain.ddd.AggregateRootId;

/** Typed identity of the GuestId aggregate. */
public record GuestId(UUID value) implements AggregateRootId<UUID>, Serializable {

  public GuestId {
    Objects.requireNonNull(value, "GuestId can not be null");
  }
}
