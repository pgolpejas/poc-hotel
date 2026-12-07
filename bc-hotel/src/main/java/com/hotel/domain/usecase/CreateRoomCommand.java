package com.hotel.domain.usecase;

import com.hotel.domain.model.RoomCandidate;
import org.springframework.validation.annotation.Validated;

@Validated
public interface CreateRoomCommand {

  void createRoom(RoomCandidate candidate);
}
