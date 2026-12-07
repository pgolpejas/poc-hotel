package com.hotel.application.usecase;

import java.util.Optional;
import java.util.UUID;

import com.hotel.domain.exception.RoomNotFoundException;
import com.hotel.domain.model.Room;
import com.hotel.domain.repository.RoomRepository;
import com.hotel.domain.usecase.DeleteRoomCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DeleteRoomCommandHandler implements DeleteRoomCommand {

  private final RoomRepository repository;

  @Transactional
  @Override
  public void deleteRoom(final UUID id) {
    final Optional<Room> optionalRoom = this.repository.findById(id);

    if (optionalRoom.isEmpty()) {
      throw new RoomNotFoundException("Room with id %s not found", id.toString());
    }
    final Room aggregate = optionalRoom.get();
    final Room deleted = aggregate.delete(java.time.Instant.now(), "system").orElse(aggregate);
    this.repository.delete(deleted);
  }
}
