package com.reservation.application.usecase;

import com.reservation.domain.exception.ReservationConflictException;
import com.reservation.domain.model.Reservation;
import com.reservation.domain.model.ReservationCandidate;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.domain.repository.ReservationRepository;
import com.reservation.domain.repository.RoomTypeInventoryRepository;
import com.reservation.domain.usecase.CreateReservationCommand;
import com.reservation.infrastructure.repository.mapper.ReservationRepositoryMapper;
import com.reservation.infrastructure.repository.mapper.RoomTypeInventoryRepositoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CreateReservationCommandHandler implements CreateReservationCommand {

	private final ReservationRepository reservationRepository;
	private final RoomTypeInventoryRepository roomTypeInventoryRepository;
	private final ReservationRepositoryMapper reservationRepositoryMapper;
	private final RoomTypeInventoryRepositoryMapper roomTypeInventoryRepositoryMapper;

	@Transactional
	@Override
	public void createReservation(final ReservationCandidate candidate) {

		if (this.reservationRepository.existsById(candidate.id())) {
			throw new ReservationConflictException("Reservation with id %s already exists", candidate.id().toString());
		}

		final Reservation newReservation = this.reservationRepositoryMapper.toAggregate(candidate);

		final List<RoomTypeInventory> roomTypeInventories = this.roomTypeInventoryRepository.findByReservationDates(
				candidate.hotelId(), candidate.roomTypeId(), candidate.start(), candidate.end());
		if (!this.hasAvailability(roomTypeInventories, candidate.start(), candidate.end())) {
			throw new ReservationConflictException("Reservation [%s,%s,%s,%s] has not availability",
					candidate.hotelId(), candidate.roomTypeId(), candidate.start(), candidate.end());
		}

		roomTypeInventories.forEach(roomTypeInventory -> roomTypeInventory.reserveOne(Instant.now(), "system")
				.ifPresent(this.roomTypeInventoryRepository::save));

		this.reservationRepository.save(newReservation);
	}

	private boolean hasAvailability(final List<RoomTypeInventory> roomTypeInventories, final LocalDate start,
			final LocalDate end) {
		final long days = Duration.between(start.atStartOfDay(), end.atStartOfDay()).toDays() + 1;

		if (days != roomTypeInventories.size()) {
			return false;
		}
		return roomTypeInventories.stream().allMatch(roomTypeInventory -> roomTypeInventory.totalInventory() > 0);
	}
}
