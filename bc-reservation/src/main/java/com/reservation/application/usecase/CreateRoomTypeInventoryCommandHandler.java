package com.reservation.application.usecase;

import com.reservation.domain.exception.ReservationConflictException;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.domain.model.RoomTypeInventoryCandidate;
import com.reservation.domain.repository.RoomTypeInventoryRepository;
import com.reservation.domain.usecase.CreateRoomTypeInventoryCommand;
import com.reservation.infrastructure.repository.mapper.RoomTypeInventoryRepositoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CreateRoomTypeInventoryCommandHandler implements CreateRoomTypeInventoryCommand {

  private final RoomTypeInventoryRepository repository;
  private final RoomTypeInventoryRepositoryMapper mapper;

  @Transactional
  @Override
  public void createRoomTypeInventory(final RoomTypeInventoryCandidate candidate) {
    if (this.repository.existsById(candidate.id())) {
      throw new ReservationConflictException("RoomTypeInventory with id %s already exists",
          candidate.id().toString());
    }
    if (this.repository.existsByUK(candidate.hotelId(), candidate.roomTypeId(),
        candidate.roomTypeInventoryDate())) {
      throw new ReservationConflictException(
          "RoomTypeInventory with hotelId %s, roomTypeId %d, inventoryDate %s already exists",
          candidate.hotelId().toString(), candidate.roomTypeId(),
          candidate.roomTypeInventoryDate().toString());
    }
    this.repository.save(this.mapper.toAggregate(candidate));
  }
}
