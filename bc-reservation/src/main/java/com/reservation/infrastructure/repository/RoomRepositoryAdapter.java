package com.reservation.infrastructure.repository;

import java.util.List;
import java.util.UUID;

import com.reservation.domain.model.Room;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.infrastructure.repository.entity.RoomProjectionEntity;
import com.reservation.infrastructure.repository.mapper.RoomRepositoryMapper;
import com.reservation.infrastructure.repository.redis.RoomRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RoomRepositoryAdapter implements RoomRepository {

  private final RoomRedisRepository roomRedisRepository;

  private final RoomRepositoryMapper roomRepositoryMapper;

  @Override
  public void save(final Room room, final UUID hotelId) {
    final RoomProjectionEntity entity = this.roomRepositoryMapper.mapToEntity(room).withHotelId(hotelId);
    final var existing = this.roomRedisRepository.findById(room.id());
    if (existing.isEmpty() || existing.get().getVersion() <= room.version()) {
      this.roomRedisRepository.save(entity);
    }
  }

  @Override
  public void deleteById(final UUID roomId) {
    this.roomRedisRepository.deleteById(roomId);
  }

  @Override
  public void deleteByHotelId(final UUID hotelId) {
    this.roomRedisRepository.deleteAll(this.roomRedisRepository.findAllByHotelId(hotelId));
  }

  @Override
  public List<Room> findByHotelId(final UUID hotelId) {
    return this.roomRedisRepository.findAllByHotelId(hotelId).stream()
        .map(this.roomRepositoryMapper::mapToAggregate)
        .toList();
  }
}
