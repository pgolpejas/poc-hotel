package com.reservation.application.usecase;

import java.util.UUID;

import com.reservation.domain.repository.HotelRepository;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.domain.usecase.DeleteRoomDataCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeleteRoomDataCommandHandler implements DeleteRoomDataCommand {

  private final HotelRepository hotelRepository;
  private final RoomRepository roomRepository;
  private final HotelReservationProjectionUpdater projectionUpdater;

  @Override
  public void deleteRoomData(final UUID roomId, final UUID hotelId) {
    this.projectionUpdater.withHotelLock(hotelId, () -> {
      this.roomRepository.deleteById(roomId);
      this.hotelRepository.findById(hotelId).ifPresent(this.projectionUpdater::refreshReservations);
    });
  }
}
