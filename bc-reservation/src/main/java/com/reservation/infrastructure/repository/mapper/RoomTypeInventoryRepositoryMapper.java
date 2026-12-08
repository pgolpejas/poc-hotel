package com.reservation.infrastructure.repository.mapper;

import com.hotel.core.domain.ddd.Metadata;
import com.reservation.domain.id.inventory.InventoryDate;
import com.reservation.domain.id.inventory.InventoryUnits;
import com.reservation.domain.id.inventory.RoomTypeInventoryId;
import com.reservation.domain.id.reservation.HotelRefId;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.infrastructure.repository.entity.RoomTypeInventoryEntity;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

import java.time.Instant;

@Mapper(uses = {
    RoomTypeInventoryIdRepositoryMapper.class,
    HotelIdRepositoryMapper.class},
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface RoomTypeInventoryRepositoryMapper {

  String SYSTEM_USER = "system";

  default RoomTypeInventoryEntity mapToEntity(RoomTypeInventory aggregate) {
    if (aggregate == null) {
      return null;
    }
    return RoomTypeInventoryEntity.builder()
        .id(aggregate.id().value())
        .roomTypeId(aggregate.roomTypeId())
        .hotelId(aggregate.hotelId().value())
        .roomTypeInventoryDate(aggregate.date().value())
        .totalInventory((int) aggregate.totalInventory())
        .totalReserved((int) aggregate.totalReserved())
        .createdAt(aggregate.metadata().createdAt())
        .createdBy(aggregate.metadata().createdBy())
        .updatedAt(aggregate.metadata().updatedAt())
        .updatedBy(aggregate.metadata().updatedBy())
        .build();
  }

  default void updateEntity(RoomTypeInventory aggregate, RoomTypeInventoryEntity entity) {
    entity.setRoomTypeId(aggregate.roomTypeId());
    entity.setHotelId(aggregate.hotelId().value());
    entity.setRoomTypeInventoryDate(aggregate.date().value());
    entity.setTotalInventory((int) aggregate.totalInventory());
    entity.setTotalReserved((int) aggregate.totalReserved());
    entity.setCreatedAt(aggregate.metadata().createdAt());
    entity.setCreatedBy(aggregate.metadata().createdBy());
    entity.setUpdatedAt(aggregate.metadata().updatedAt());
    entity.setUpdatedBy(aggregate.metadata().updatedBy());
  }

  default RoomTypeInventory mapToAggregate(RoomTypeInventoryEntity entity) {
    if (entity == null) {
      return null;
    }
    final Instant created = entity.getCreatedAt() == null ? Instant.now() : entity.getCreatedAt();
    return RoomTypeInventory.restore(
        new RoomTypeInventoryId(entity.getId()),
        entity.getVersion(),
        new RoomTypeInventory.Details(
            new HotelRefId(entity.getHotelId()),
            entity.getRoomTypeId(),
            new InventoryDate(entity.getRoomTypeInventoryDate()),
            new InventoryUnits(entity.getTotalInventory()),
            new InventoryUnits(entity.getTotalReserved() == null ? 0 : entity.getTotalReserved())),
        new Metadata(created, entity.getCreatedBy() == null ? SYSTEM_USER : entity.getCreatedBy(),
            created, SYSTEM_USER, null, null));
  }

  default RoomTypeInventory toAggregate(
      com.reservation.domain.model.RoomTypeInventoryCandidate candidate) {
    return RoomTypeInventory.create(new RoomTypeInventoryId(candidate.id()),
        new RoomTypeInventory.Details(new HotelRefId(candidate.hotelId()), candidate.roomTypeId(),
            new InventoryDate(candidate.roomTypeInventoryDate()),
            new InventoryUnits(candidate.totalInventory()), new InventoryUnits(candidate.totalReserved())),
        Instant.now(), SYSTEM_USER);
  }
}
