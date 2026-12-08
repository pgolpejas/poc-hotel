package com.hotel.infrastructure.controller.mapper;

import com.hotel.domain.model.Hotel;
import com.hotel.domain.model.HotelCandidate;
import com.hotel.openapi.model.HotelDto;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(uses = {
    HotelIdMapper.class},
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface HotelMapper {

  default HotelDto mapToDTO(final Hotel aggregate) {
    if (aggregate == null) {
      return null;
    }

    return new HotelDto()
        .id(aggregate.id().value())
        .version(aggregate.version().value())
        .name(aggregate.name().value())
        .address(aggregate.address().street())
        .city(aggregate.address().city())
        .state(aggregate.address().state())
        .country(aggregate.address().country())
        .postalCode(aggregate.address().postalCode());
  }

  HotelCandidate mapToCandidate(HotelDto entity);
}
