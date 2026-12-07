package com.hotel.domain.id.room;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import com.hotel.core.domain.ddd.AggregateRootId;

/** Typed identity of the Room aggregate. */
public record RoomId(UUID value) implements AggregateRootId<UUID>, Serializable {

  public RoomId {
    Objects.requireNonNull(value, "RoomId can not be null");
  }
}
