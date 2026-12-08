package com.hotel.domain.model;

import java.util.UUID;

import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.room.RoomId;

/**
 * Intention record carrying the raw data to build a Room via the aggregate
 * factories. Produced by the REST layer.
 */
public record RoomCandidate(UUID id, UUID hotelId, Integer roomTypeId, String name, Integer floor,
    String roomNumber, Boolean available) {

  public RoomId roomId() {
    return new RoomId(this.id);
  }

  public HotelId parentHotelId() {
    return new HotelId(this.hotelId);
  }
}
