package com.reservation.infrastructure.repository.mapper;

import com.hotel.core.domain.ddd.Metadata;
import com.reservation.domain.id.reservation.GuestId;
import com.reservation.domain.id.reservation.HotelRefId;
import com.reservation.domain.id.reservation.ReservationDates;
import com.reservation.domain.id.reservation.ReservationId;
import com.reservation.domain.id.reservation.ReservationStatus;
import com.reservation.domain.model.Reservation;
import com.reservation.infrastructure.repository.entity.ReservationEntity;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

import java.time.Instant;

@Mapper(uses = {
    ReservationIdRepositoryMapper.class,
    GuestIdRepositoryMapper.class,
    HotelIdRepositoryMapper.class},
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface ReservationRepositoryMapper {

  String SYSTEM_USER = "system";

  default ReservationEntity mapToEntity(Reservation aggregate) {
    if (aggregate == null) {
      return null;
    }
    return ReservationEntity.builder()
        .id(aggregate.id().value())
        .roomTypeId(aggregate.roomTypeId())
        .hotelId(aggregate.hotelId().value())
        .guestId(aggregate.guest().value())
        .start(aggregate.dates().start())
        .end(aggregate.dates().end())
        .status(aggregate.status() == null ? null : aggregate.status().value())
        .createdAt(aggregate.metadata().createdAt())
        .createdBy(aggregate.metadata().createdBy())
        .updatedAt(aggregate.metadata().updatedAt())
        .updatedBy(aggregate.metadata().updatedBy())
        .build();
  }

  default void updateEntity(Reservation aggregate, ReservationEntity entity) {
    entity.setRoomTypeId(aggregate.roomTypeId());
    entity.setHotelId(aggregate.hotelId().value());
    entity.setGuestId(aggregate.guest().value());
    entity.setStart(aggregate.dates().start());
    entity.setEnd(aggregate.dates().end());
    entity.setStatus(aggregate.status() == null ? null : aggregate.status().value());
    entity.setCreatedAt(aggregate.metadata().createdAt());
    entity.setCreatedBy(aggregate.metadata().createdBy());
    entity.setUpdatedAt(aggregate.metadata().updatedAt());
    entity.setUpdatedBy(aggregate.metadata().updatedBy());
  }

  default Reservation mapToAggregate(ReservationEntity entity) {
    if (entity == null) {
      return null;
    }
    final Instant created = entity.getCreatedAt() == null ? Instant.now() : entity.getCreatedAt();
    return Reservation.restore(
        new ReservationId(entity.getId()),
        entity.getVersion(),
        new Reservation.Details(
            new HotelRefId(entity.getHotelId()),
            entity.getRoomTypeId(),
            new GuestId(entity.getGuestId()),
            new ReservationDates(entity.getStart(), entity.getEnd()),
            entity.getStatus() == null ? null : new ReservationStatus(entity.getStatus())),
        new Metadata(created, entity.getCreatedBy() == null ? SYSTEM_USER : entity.getCreatedBy(),
            created, SYSTEM_USER, null, null));
  }

  default Reservation toAggregate(com.reservation.domain.model.ReservationCandidate candidate) {
    return Reservation.create(new ReservationId(candidate.id()), new Reservation.Details(
        new HotelRefId(candidate.hotelId()),
        candidate.roomTypeId(),
        new GuestId(candidate.guestId()),
        new ReservationDates(candidate.start(), candidate.end()),
        candidate.status() == null ? null : new ReservationStatus(candidate.status())),
        Instant.now(), SYSTEM_USER);
  }
}
