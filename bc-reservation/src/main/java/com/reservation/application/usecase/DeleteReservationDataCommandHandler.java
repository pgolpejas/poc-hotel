package com.reservation.application.usecase;

import java.util.UUID;

import com.reservation.domain.repository.AggregatedReservationRepository;
import com.reservation.domain.usecase.DeleteReservationDataCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeleteReservationDataCommandHandler implements DeleteReservationDataCommand {

  private final AggregatedReservationRepository aggregatedReservationRepository;

  @Override
  public void deleteReservationData(final UUID reservationId) {
    this.aggregatedReservationRepository.deleteById(reservationId);
  }
}
