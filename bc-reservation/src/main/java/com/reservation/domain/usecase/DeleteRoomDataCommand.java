package com.reservation.domain.usecase;

import java.util.UUID;

import org.springframework.validation.annotation.Validated;

@Validated
public interface DeleteRoomDataCommand {

  void deleteRoomData(UUID roomId, UUID hotelId);
}
