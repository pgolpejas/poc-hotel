package com.reservation.domain.usecase;

import java.util.UUID;

public interface DeleteReservationDataCommand {

  void deleteReservationData(UUID reservationId);
}
