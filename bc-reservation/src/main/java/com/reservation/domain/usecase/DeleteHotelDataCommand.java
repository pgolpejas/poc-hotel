package com.reservation.domain.usecase;

import java.util.UUID;

import org.springframework.validation.annotation.Validated;

@Validated
public interface DeleteHotelDataCommand {

  void deleteHotelData(UUID hotelId);
}
