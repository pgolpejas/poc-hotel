package com.reservation.application.usecase;

import java.util.concurrent.TimeUnit;

import com.reservation.domain.model.Hotel;
import com.reservation.domain.repository.HotelRepository;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.domain.usecase.CreateHotelDataCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StopWatch;

@Component
@RequiredArgsConstructor
@Slf4j
public class CreateHotelDataCommandHandler implements CreateHotelDataCommand {
  private final HotelRepository hotelRepository;

  private final RoomRepository roomRepository;

  private final HotelReservationProjectionUpdater projectionUpdater;

  @Override
  public void createHotelData(final Hotel hotel) {
    final StopWatch stopWatch = new StopWatch();

    this.projectionUpdater.withHotelLock(hotel.id(), () -> {
      stopWatch.start("redis-save");
      final Hotel hotelToUpdate = this.hotelRepository.findById(hotel.id()).orElse(hotel);
      hotelToUpdate.updateHotel(hotel);
      hotelToUpdate.updateRooms(this.roomRepository.findByHotelId(hotel.id()));
      this.hotelRepository.save(hotelToUpdate);
      stopWatch.stop();

      stopWatch.start("reservation-upsert");
      this.projectionUpdater.refreshReservations(hotelToUpdate);
      stopWatch.stop();
    });
    log.atInfo().log(() -> stopWatch.prettyPrint(TimeUnit.MILLISECONDS));
  }
}
