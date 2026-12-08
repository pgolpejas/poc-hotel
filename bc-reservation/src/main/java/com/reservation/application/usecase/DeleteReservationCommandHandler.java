package com.reservation.application.usecase;

import com.reservation.domain.exception.ReservationNotFoundException;
import com.reservation.domain.model.Reservation;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.domain.repository.ReservationRepository;
import com.reservation.domain.repository.RoomTypeInventoryRepository;
import com.reservation.domain.usecase.DeleteReservationCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DeleteReservationCommandHandler implements DeleteReservationCommand {

  private final ReservationRepository reservationRepository;
  private final RoomTypeInventoryRepository roomTypeInventoryRepository;

  @Transactional
  @Override
  public void deleteReservation(final UUID id) {

    final Optional<Reservation> optionalReservation = this.reservationRepository.findById(id);

    if (optionalReservation.isEmpty()) {
      throw new ReservationNotFoundException("Reservation with id %s not found", id.toString());
    }
    final Reservation aggregate = optionalReservation.get();

    this.roomTypeInventoryRepository.findByReservationDates(aggregate.hotelId().value(),
        aggregate.roomTypeId(), aggregate.dates().start(), aggregate.dates().end())
      .forEach(roomTypeInventory -> roomTypeInventory.releaseOne(Instant.now(), "system")
          .ifPresent(this.roomTypeInventoryRepository::save));

    aggregate.delete(Instant.now(), "system").ifPresent(this.reservationRepository::delete);
  }
}
