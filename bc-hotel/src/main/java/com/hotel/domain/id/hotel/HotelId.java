package com.hotel.domain.id.hotel;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import com.hotel.core.domain.ddd.AggregateRootId;

/** Typed identity of the Hotel aggregate. */
public record HotelId(UUID value) implements AggregateRootId<UUID>, Serializable {

  public HotelId {
    Objects.requireNonNull(value, "HotelId can not be null");
  }
}
