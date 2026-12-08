package com.reservation.infrastructure.repository.redis;

import java.util.List;
import java.util.UUID;

import com.reservation.infrastructure.repository.entity.RoomProjectionEntity;
import org.springframework.data.repository.CrudRepository;

public interface RoomRedisRepository extends CrudRepository<RoomProjectionEntity, UUID> {

  List<RoomProjectionEntity> findAllByHotelId(UUID hotelId);
}
