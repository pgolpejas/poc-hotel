package com.reservation.domain.error;

import java.util.List;

import com.hotel.core.domain.ddd.InvalidDomainError;

/** Typed invalid state of the RoomTypeInventory aggregate. */
public final class InvalidRoomTypeInventoryError extends InvalidDomainError {

  public InvalidRoomTypeInventoryError(final List<String> issues) {
    super("RoomTypeInventory", issues);
  }
}
