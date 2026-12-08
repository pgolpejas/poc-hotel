package com.hotel.infrastructure.repository.mapper;

import com.hotel.core.domain.ddd.Metadata;
import com.hotel.domain.model.Room;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.room.RoomFloor;
import com.hotel.domain.id.room.RoomId;
import com.hotel.domain.id.room.RoomName;
import com.hotel.domain.id.room.RoomNumber;
import com.hotel.infrastructure.entity.RoomEntity;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

import java.time.Instant;

@Mapper(uses = {
        RoomIdRepositoryMapper.class,
        HotelIdRepositoryMapper.class},
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        componentModel = "spring")
public interface RoomRepositoryMapper {

    String SYSTEM_USER = "system";

    default RoomEntity mapToEntity(Room aggregate) {
        if (aggregate == null) {
            return null;
        }
        return RoomEntity.builder()
            .id(aggregate.id().value())
            .roomTypeId(aggregate.roomTypeId())
            .hotelId(aggregate.hotelId().value())
            .name(aggregate.name() == null ? null : aggregate.name().value())
            .floor(aggregate.floor().value())
            .roomNumber(aggregate.roomNumber().value())
            .available(aggregate.available())
            .createdAt(aggregate.metadata().createdAt())
            .createdBy(aggregate.metadata().createdBy())
            .updatedAt(aggregate.metadata().updatedAt())
            .updatedBy(aggregate.metadata().updatedBy())
            .build();
    }

    default void updateEntity(Room aggregate, RoomEntity entity) {
        entity.setRoomTypeId(aggregate.roomTypeId());
        entity.setHotelId(aggregate.hotelId().value());
        entity.setName(aggregate.name() == null ? null : aggregate.name().value());
        entity.setFloor(aggregate.floor().value());
        entity.setRoomNumber(aggregate.roomNumber().value());
        entity.setAvailable(aggregate.available());
        entity.setCreatedAt(aggregate.metadata().createdAt());
        entity.setCreatedBy(aggregate.metadata().createdBy());
        entity.setUpdatedAt(aggregate.metadata().updatedAt());
        entity.setUpdatedBy(aggregate.metadata().updatedBy());
    }

    default Room mapToAggregate(RoomEntity entity) {
        if (entity == null) {
            return null;
        }
        return Room.restore(
            new RoomId(entity.getId()),
            entity.getVersion(),
            new Room.Details(
                entity.getRoomTypeId(),
                new HotelId(entity.getHotelId()),
                new RoomName(entity.getName()),
                new RoomFloor(entity.getFloor()),
                new RoomNumber(entity.getRoomNumber()),
                entity.isAvailable()),
            toMetadata(entity));
    }

    default Room toAggregate(com.hotel.domain.model.RoomCandidate candidate) {
        return Room.create(candidate.roomId(), new Room.Details(
            candidate.roomTypeId(),
            candidate.parentHotelId(),
            candidate.name() == null ? null : new RoomName(candidate.name()),
            new RoomFloor(candidate.floor()),
            new RoomNumber(candidate.roomNumber()),
            Boolean.TRUE.equals(candidate.available())),
            Instant.now(), SYSTEM_USER);
    }

    default Metadata toMetadata(RoomEntity entity) {
        if (entity.getCreatedAt() == null) {
            return Metadata.create(Instant.now(), SYSTEM_USER);
        }
        final Instant created = entity.getCreatedAt();
        final Instant updated = entity.getUpdatedAt();
        return new Metadata(created, entity.getCreatedBy(),
            updated == null ? created : updated,
            entity.getUpdatedBy() == null ? entity.getCreatedBy() : entity.getUpdatedBy(),
            null, null);
    }

}
