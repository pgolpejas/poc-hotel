package com.reservation.application.usecase;

import java.util.UUID;

import com.reservation.domain.repository.HotelRepository;
import com.reservation.domain.usecase.DeleteHotelDataCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeleteHotelDataCommandHandler implements DeleteHotelDataCommand {

  private final HotelRepository hotelRepository;

  @Override
  public void deleteHotelData(final UUID hotelId) {
    this.hotelRepository.deleteById(hotelId);
  }
}
