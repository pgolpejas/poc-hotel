package com.reservation.domain.usecase;

import com.reservation.domain.model.RoomTypeInventoryCandidate;
import org.springframework.validation.annotation.Validated;

@Validated
public interface CreateRoomTypeInventoryCommand {

  void createRoomTypeInventory(RoomTypeInventoryCandidate candidate);
}
