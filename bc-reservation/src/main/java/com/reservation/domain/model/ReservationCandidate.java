package com.reservation.domain.model;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Intention record carrying raw reservation data from the REST layer into the
 * aggregate factories.
 */
public record ReservationCandidate(UUID id, UUID hotelId, Integer roomTypeId, UUID guestId,
    LocalDate start, LocalDate end, String status) {
}
