package com.reservation.domain.event;

public record RoomTypeInventoryState(
    String id,
    String hotelId,
    Integer roomTypeId,
    String date,
    Long totalInventory,
    Long totalReserved) {
}
