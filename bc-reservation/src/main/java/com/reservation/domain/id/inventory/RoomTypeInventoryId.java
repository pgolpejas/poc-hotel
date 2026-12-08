package com.reservation.domain.id.inventory;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import com.hotel.core.domain.ddd.AggregateRootId;

/** Typed identity of the RoomTypeInventoryId aggregate. */
public record RoomTypeInventoryId(UUID value) implements AggregateRootId<UUID>, Serializable {

  public RoomTypeInventoryId {
    Objects.requireNonNull(value, "RoomTypeInventoryId can not be null");
  }
}
