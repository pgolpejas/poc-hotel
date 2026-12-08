package com.reservation.domain.repository;

import java.util.List;
import java.util.UUID;

import com.reservation.domain.model.Room;

public interface RoomRepository {

  void save(Room room, UUID hotelId);

  void deleteById(UUID roomId);

  void deleteByHotelId(UUID hotelId);

  List<Room> findByHotelId(UUID hotelId);
}
