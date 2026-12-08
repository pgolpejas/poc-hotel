package com.reservation.infrastructure.repository.mapper;

import com.reservation.domain.model.Room;
import com.reservation.infrastructure.repository.entity.RoomProjectionEntity;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

@Mapper(injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    componentModel = "spring")
public interface RoomRepositoryMapper {

  Room mapToAggregate(RoomProjectionEntity entity);

  RoomProjectionEntity mapToEntity(Room aggregate);

}
