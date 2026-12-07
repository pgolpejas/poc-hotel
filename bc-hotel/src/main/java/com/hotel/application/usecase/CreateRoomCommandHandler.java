package com.hotel.application.usecase;

import com.hotel.domain.exception.RoomConflictException;
import com.hotel.domain.model.Room;
import com.hotel.domain.model.RoomCandidate;
import com.hotel.domain.repository.RoomRepository;
import com.hotel.domain.usecase.CreateRoomCommand;
import com.hotel.infrastructure.repository.mapper.RoomRepositoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CreateRoomCommandHandler implements CreateRoomCommand {

  private final RoomRepository repository;
  private final RoomRepositoryMapper roomRepositoryMapper;

  @Transactional
  @Override
  public void createRoom(final RoomCandidate candidate) {
    if (this.repository.existsById(candidate.id())) {
      throw new RoomConflictException("Room with id %s already exists", candidate.id().toString());
    }
    if (this.repository.existsByUK(candidate.hotelId(), candidate.roomTypeId(), candidate.floor(),
        candidate.roomNumber())) {
      throw new RoomConflictException("Room with hotelId %s, roomTypeId %d, floor %d, roomNumber %s already exists",
          candidate.hotelId().toString(), candidate.roomTypeId(), candidate.floor(), candidate.roomNumber());
    }

    final Room newRoom = this.roomRepositoryMapper.toAggregate(candidate);
    this.repository.save(newRoom);
  }
}
