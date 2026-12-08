package com.hotel.infrastructure.controller.mapper;

import com.hotel.domain.model.Room;
import com.hotel.domain.model.RoomCandidate;
import com.hotel.openapi.model.RoomDto;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(uses = {
    RoomIdMapper.class,
    HotelIdMapper.class},
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface RoomMapper {

  default RoomDto mapToDTO(final Room aggregate) {
    if (aggregate == null) {
      return null;
    }

    return new RoomDto()
        .id(aggregate.id().value())
        .version(aggregate.version())
        .roomTypeId(aggregate.roomTypeId())
        .hotelId(aggregate.hotelId().value())
        .name(aggregate.name() == null ? null : aggregate.name().value())
        .floor(aggregate.floor().value())
        .roomNumber(aggregate.roomNumber().value())
        .available(aggregate.available());
  }

  RoomCandidate mapToCandidate(RoomDto entity);
}
