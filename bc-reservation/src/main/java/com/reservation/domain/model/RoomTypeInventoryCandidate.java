package com.reservation.domain.model;

import java.time.LocalDate;
import java.util.UUID;

/** Intention record for RoomTypeInventory factories. */
public record RoomTypeInventoryCandidate(UUID id, UUID hotelId, Integer roomTypeId,
    LocalDate roomTypeInventoryDate, long totalInventory, long totalReserved) {
}
