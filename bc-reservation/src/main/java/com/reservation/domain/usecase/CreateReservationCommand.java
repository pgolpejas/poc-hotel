package com.reservation.domain.usecase;

import com.reservation.domain.model.ReservationCandidate;
import org.springframework.validation.annotation.Validated;

@Validated
public interface CreateReservationCommand {

  void createReservation(ReservationCandidate candidate);
}
