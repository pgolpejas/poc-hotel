package com.hotel.domain.usecase;

import com.hotel.domain.model.RoomCandidate;
import org.springframework.validation.annotation.Validated;

@Validated
public interface UpdateRoomCommand {

  void updateRoom(RoomCandidate candidate);
}
