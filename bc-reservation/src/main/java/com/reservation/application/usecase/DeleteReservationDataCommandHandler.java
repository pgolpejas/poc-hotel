package com.reservation.application.usecase;

import java.util.Optional;
import java.util.UUID;

import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.repository.AggregatedReservationRepository;
import com.reservation.domain.usecase.DeleteReservationDataCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeleteReservationDataCommandHandler implements DeleteReservationDataCommand {

  private final AggregatedReservationRepository aggregatedReservationRepository;

  private final HotelReservationProjectionUpdater projectionUpdater;

  @Override
  public void deleteReservationData(final UUID reservationId) {
    final Optional<AggregatedReservation> existing = this.aggregatedReservationRepository.findById(reservationId);
    existing.ifPresentOrElse(reservation -> this.projectionUpdater.withHotelLock(
        reservation.getHotelId(), () -> this.aggregatedReservationRepository.deleteById(reservationId)),
        () -> this.aggregatedReservationRepository.deleteById(reservationId));
  }
}
