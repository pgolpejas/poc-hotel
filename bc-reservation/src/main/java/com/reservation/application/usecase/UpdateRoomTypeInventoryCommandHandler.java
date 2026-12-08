package com.reservation.application.usecase;

import com.reservation.domain.exception.ReservationNotFoundException;
import com.reservation.domain.id.inventory.InventoryUnits;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.domain.repository.RoomTypeInventoryRepository;
import com.reservation.domain.usecase.UpdateRoomTypeInventoryCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UpdateRoomTypeInventoryCommandHandler implements UpdateRoomTypeInventoryCommand {

  private final RoomTypeInventoryRepository repository;

  @Transactional
  @Override
  public void updateRoomTypeInventory(final com.reservation.domain.model.RoomTypeInventoryCandidate candidate) {
    final Optional<RoomTypeInventory> aggregate = this.repository.findById(candidate.id());

    if (aggregate.isEmpty()) {
      throw new ReservationNotFoundException("RoomTypeInventory with id %s not found",
          candidate.id().toString());
    }
    aggregate.get().update(new InventoryUnits(candidate.totalInventory()),
        new InventoryUnits(candidate.totalReserved()), Instant.now(), "system")
      .ifPresent(this.repository::save);
  }
}
