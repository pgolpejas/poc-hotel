package com.reservation.domain.usecase;

import com.reservation.domain.model.RoomTypeInventoryCandidate;

public interface UpdateRoomTypeInventoryCommand {

  void updateRoomTypeInventory(RoomTypeInventoryCandidate candidate);
}
