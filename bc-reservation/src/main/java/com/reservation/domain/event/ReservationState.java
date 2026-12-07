package com.reservation.domain.event;

public record ReservationState(
    String id,
    String hotelId,
    Integer roomTypeId,
    String guestId,
    String start,
    String end,
    String status) {
}
