package com.reservation.application.usecase;

import com.reservation.domain.exception.ReservationNotFoundException;
import com.reservation.domain.model.Reservation;
import com.reservation.domain.model.ReservationCandidate;
import com.reservation.domain.id.reservation.GuestId;
import com.reservation.domain.id.reservation.ReservationDates;
import com.reservation.domain.id.reservation.ReservationStatus;
import com.reservation.domain.repository.ReservationRepository;
import com.reservation.domain.repository.RoomTypeInventoryRepository;
import com.reservation.domain.usecase.UpdateReservationCommand;
import com.reservation.infrastructure.repository.mapper.ReservationRepositoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UpdateReservationCommandHandler implements UpdateReservationCommand {

  private static final String SYSTEM_USER = "system";

  private final ReservationRepository reservationRepository;
  private final RoomTypeInventoryRepository roomTypeInventoryRepository;
  private final ReservationRepositoryMapper reservationRepositoryMapper;

  @Transactional
  @Override
  public void updateReservation(final ReservationCandidate candidate) {

    final Optional<Reservation> optionalReservation = this.reservationRepository.findById(candidate.id());

    if (optionalReservation.isEmpty()) {
      throw new ReservationNotFoundException("Reservation with id %s not found", candidate.id().toString());
    }
    final Reservation aggregate = optionalReservation.get();

    final ReservationDates newDates = new ReservationDates(candidate.start(), candidate.end());

    if (aggregate.datesChanged(newDates)) {
      this.roomTypeInventoryRepository
          .findByReservationDates(aggregate.hotelId().value(), aggregate.roomTypeId(),
              aggregate.dates().start(), aggregate.dates().end())
          .forEach(roomTypeInventory -> roomTypeInventory.releaseOne(Instant.now(), SYSTEM_USER)
              .ifPresent(this.roomTypeInventoryRepository::save));

      this.roomTypeInventoryRepository
          .findByReservationDates(candidate.hotelId(), candidate.roomTypeId(), candidate.start(),
              candidate.end())
          .forEach(roomTypeInventory -> roomTypeInventory.reserveOne(Instant.now(), SYSTEM_USER)
              .ifPresent(this.roomTypeInventoryRepository::save));
    }

    aggregate.update(candidate.roomTypeId(), new GuestId(candidate.guestId()), newDates,
        candidate.status() == null ? null : new ReservationStatus(candidate.status()),
        Instant.now(), SYSTEM_USER)
      .ifPresent(this.reservationRepository::save);
  }
}
