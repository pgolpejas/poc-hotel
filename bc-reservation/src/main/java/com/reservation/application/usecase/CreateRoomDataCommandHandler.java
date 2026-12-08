package com.reservation.application.usecase;

import java.util.UUID;

import com.reservation.domain.model.Room;
import com.reservation.domain.repository.HotelRepository;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.domain.usecase.CreateRoomDataCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CreateRoomDataCommandHandler implements CreateRoomDataCommand {

  private final HotelRepository hotelRepository;

  private final RoomRepository roomRepository;

  private final HotelReservationProjectionUpdater projectionUpdater;

  @Override
  public void createRoomData(final Room room, final UUID hotelId) {
    this.projectionUpdater.withHotelLock(hotelId, () -> {
      this.roomRepository.save(room, hotelId);
      this.hotelRepository.findById(hotelId).ifPresent(this.projectionUpdater::refreshReservations);
    });
  }
}
