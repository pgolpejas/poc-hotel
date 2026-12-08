package com.hotel.domain.event;

public record RoomState(
    String id,
    Integer roomTypeId,
    String hotelId,
    String name,
    Integer floor,
    String roomNumber,
    Boolean available) {
}
