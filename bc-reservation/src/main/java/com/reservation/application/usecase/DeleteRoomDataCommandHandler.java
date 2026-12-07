package com.reservation.application.usecase;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hotel.core.domain.dto.PaginationResponse;
import com.reservation.domain.dto.AggregatedReservationCriteria;
import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.model.Hotel;
import com.reservation.domain.repository.AggregatedReservationRepository;
import com.reservation.domain.repository.HotelRepository;
import com.reservation.domain.usecase.DeleteRoomDataCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeleteRoomDataCommandHandler implements DeleteRoomDataCommand {

  private final AggregatedReservationRepository aggregatedReservationRepository;
  private final HotelRepository hotelRepository;

  @Override
  public void deleteRoomData(final UUID roomId, final UUID hotelId) {
    final Optional<Hotel> existingHotel = this.hotelRepository.findById(hotelId);
    if (existingHotel.isEmpty()) {
      return;
    }
    final Hotel hotel = existingHotel.get();
    hotel.removeRoom(roomId);
    this.hotelRepository.save(hotel);

    final PaginationResponse<AggregatedReservation> reservations =
        this.aggregatedReservationRepository.searchBySelection(AggregatedReservationCriteria.builder()
            .hotelIds(Set.of(hotelId))
            .page(0)
            .limit(-1)
            .sortDirection("ASC")
            .sortBy("start_date")
            .build());
    reservations.data().forEach(reservation -> {
      reservation.updateHotel(hotel);
      this.aggregatedReservationRepository.update(reservation);
    });
  }
}
