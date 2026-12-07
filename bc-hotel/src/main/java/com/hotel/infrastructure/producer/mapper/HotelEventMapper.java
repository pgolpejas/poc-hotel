package com.hotel.infrastructure.producer.mapper;

import com.hotel.domain.avro.v1.HotelCreated;
import com.hotel.domain.avro.v1.HotelDeleted;
import com.hotel.domain.avro.v1.HotelSnapshot;
import com.hotel.domain.avro.v1.HotelUpdated;
import com.hotel.domain.event.HotelDomainEvent.HotelCreatedEvent;
import com.hotel.domain.event.HotelDomainEvent.HotelDeletedEvent;
import com.hotel.domain.event.HotelDomainEvent.HotelUpdatedEvent;
import com.hotel.domain.model.Hotel;
import com.hotel.domain.model.HotelId;
import org.mapstruct.Mapper;

import java.util.UUID;

@Mapper(componentModel = "spring")
@SuppressWarnings("java:S6204")
public interface HotelEventMapper {

    default HotelSnapshot mapHotel(Hotel aggregate) {
        if (aggregate == null) {
            return null;
        }
        return HotelSnapshot.newBuilder()
            .setId(aggregate.id().value())
            .setVersion(aggregate.version().value())
            .setName(aggregate.name().value())
            .setAddress(aggregate.address().street())
            .setCity(aggregate.address().city())
            .setState(aggregate.address().state())
            .setCountry(aggregate.address().country())
            .setPostalCode(aggregate.address().postalCode())
            .build();
    }

    HotelCreated mapHotelCreated(HotelCreatedEvent event);

    HotelDeleted mapHotelDeleted(HotelDeletedEvent event);

    HotelUpdated mapHotelUpdated(HotelUpdatedEvent event);

    default UUID mapId(final HotelId id) {
        return id.value();
    }

}
