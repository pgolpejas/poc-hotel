package com.hotel.infrastructure.repository.mapper;

import com.hotel.core.domain.ddd.Metadata;
import com.hotel.domain.model.Hotel;
import com.hotel.domain.model.HotelCandidate;
import com.hotel.domain.id.hotel.Address;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.hotel.HotelName;
import com.hotel.domain.id.hotel.HotelVersion;
import com.hotel.infrastructure.entity.HotelEntity;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;

import java.time.Instant;

@Mapper(uses = {
        HotelIdRepositoryMapper.class},
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        componentModel = "spring")
public interface HotelRepositoryMapper {

    String SYSTEM_USER = "system";

    default HotelEntity mapToEntity(Hotel aggregate) {
        if (aggregate == null) {
            return null;
        }
        return HotelEntity.builder()
            .id(aggregate.id().value())
            .name(aggregate.name().value())
            .address(aggregate.address().street())
            .city(aggregate.address().city())
            .state(aggregate.address().state())
            .country(aggregate.address().country())
            .postalCode(aggregate.address().postalCode())
            .createdAt(aggregate.metadata().createdAt())
            .createdBy(aggregate.metadata().createdBy())
            .updatedAt(aggregate.metadata().updatedAt())
            .updatedBy(aggregate.metadata().updatedBy())
            .build();
    }

    default void updateEntity(Hotel aggregate, HotelEntity entity) {
        entity.setName(aggregate.name().value());
        entity.setAddress(aggregate.address().street());
        entity.setCity(aggregate.address().city());
        entity.setState(aggregate.address().state());
        entity.setCountry(aggregate.address().country());
        entity.setPostalCode(aggregate.address().postalCode());
        entity.setCreatedAt(aggregate.metadata().createdAt());
        entity.setCreatedBy(aggregate.metadata().createdBy());
        entity.setUpdatedAt(aggregate.metadata().updatedAt());
        entity.setUpdatedBy(aggregate.metadata().updatedBy());
    }

    default Hotel mapToAggregate(HotelEntity entity) {
        if (entity == null) {
            return null;
        }
        return Hotel.restore(
            new HotelId(entity.getId()),
            new HotelVersion(entity.getVersion()),
            new HotelName(entity.getName()),
            new Address(entity.getAddress(), entity.getCity(), entity.getState(),
                entity.getCountry(), entity.getPostalCode()),
            toMetadata(entity));
    }

    default Hotel toAggregate(HotelCandidate candidate) {
        return Hotel.create(candidate.hotelId(), candidate.hotelName(), candidate.addressVo(),
            Instant.now(), SYSTEM_USER);
    }

    default Metadata toMetadata(HotelEntity entity) {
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
