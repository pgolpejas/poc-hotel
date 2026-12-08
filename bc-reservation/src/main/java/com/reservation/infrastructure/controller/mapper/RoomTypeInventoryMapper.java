package com.reservation.infrastructure.controller.mapper;

import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.domain.model.RoomTypeInventoryCandidate;
import com.reservation.openapi.model.RoomTypeInventoryDto;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(uses = {
    RoomTypeInventoryIdMapper.class,
    HotelIdMapper.class},
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface RoomTypeInventoryMapper {

  default RoomTypeInventoryDto mapToDTO(final RoomTypeInventory aggregate) {
    if (aggregate == null) {
      return null;
    }

    return new RoomTypeInventoryDto()
        .id(aggregate.id().value())
        .version(aggregate.version())
        .hotelId(aggregate.hotelId().value())
        .roomTypeId(aggregate.roomTypeId())
        .roomTypeInventoryDate(aggregate.date().value())
        .totalInventory(Math.toIntExact(aggregate.totalInventory()))
        .totalReserved(Math.toIntExact(aggregate.totalReserved()));
  }

  RoomTypeInventoryCandidate mapToCandidate(RoomTypeInventoryDto entity);
}
