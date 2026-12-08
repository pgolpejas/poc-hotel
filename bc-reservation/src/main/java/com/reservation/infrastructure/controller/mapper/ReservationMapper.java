package com.reservation.infrastructure.controller.mapper;

import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.model.Reservation;
import com.reservation.domain.model.ReservationCandidate;
import com.reservation.openapi.model.AggregatedReservationDto;
import com.reservation.openapi.model.ReservationDto;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(uses = {
    ReservationIdMapper.class,
    GuestIdMapper.class,
    HotelIdMapper.class
},
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface ReservationMapper {

  default ReservationDto mapToDTO(final Reservation aggregate) {
    if (aggregate == null) {
      return null;
    }

    return new ReservationDto()
        .id(aggregate.id().value())
        .version(aggregate.version())
        .hotelId(aggregate.hotelId().value())
        .roomTypeId(aggregate.roomTypeId())
        .guestId(aggregate.guest().value())
        .start(aggregate.dates().start())
        .end(aggregate.dates().end())
        .status(aggregate.status() == null ? null : aggregate.status().value());
  }

  AggregatedReservationDto mapToAggregateResponseDTO(AggregatedReservation.Reservation aggregate);

  ReservationCandidate mapToCandidate(ReservationDto entity);
}
