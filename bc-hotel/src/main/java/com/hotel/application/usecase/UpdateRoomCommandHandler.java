package com.hotel.application.usecase;

import java.util.Optional;

import com.hotel.domain.exception.RoomNotFoundException;
import com.hotel.domain.model.Room;
import com.hotel.domain.model.RoomCandidate;
import com.hotel.domain.id.room.RoomFloor;
import com.hotel.domain.id.room.RoomName;
import com.hotel.domain.id.room.RoomNumber;
import com.hotel.domain.repository.RoomRepository;
import com.hotel.domain.usecase.UpdateRoomCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class UpdateRoomCommandHandler implements UpdateRoomCommand {

  private final RoomRepository repository;

  @Transactional
  @Override
  public void updateRoom(final RoomCandidate candidate) {

    final Optional<Room> optionalRoom = this.repository.findById(candidate.roomId().value());

    if (optionalRoom.isEmpty()) {
      throw new RoomNotFoundException("Room with id %s not found", candidate.id().toString());
    }
    final Room aggregate = optionalRoom.get();

    final Optional<Room> updated =
        aggregate.update(
        candidate.name() == null ? null : new RoomName(candidate.name()),
        new RoomFloor(candidate.floor()),
        new RoomNumber(candidate.roomNumber()),
        candidate.available(),
        java.time.Instant.now(), "system");
    if (updated.isPresent()) {
      this.repository.save(updated.get());
    }
  }
}
