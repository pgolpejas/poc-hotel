package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

import java.util.function.Consumer;
import java.util.UUID;

import com.reservation.domain.model.Hotel;
import com.reservation.domain.usecase.DeleteHotelDataCommand;
import com.reservation.domain.usecase.CreateHotelDataCommand;
import com.hotel.inbox.InboxConsumer;
import com.hotel.event.v1.HotelEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class HotelDataConsumer {

  private final CreateHotelDataCommand createHotelDataCommand;

  private final DeleteHotelDataCommand deleteHotelDataCommand;

  @Bean
  @InboxConsumer(consumerId = "group-reservation-hotel-projection")
  public Consumer<Message<HotelEvent>> handleHotel() {
    return message -> {
      log.info("[DATA-INPUT-HEADER-RECEIVED]: {}", message.getHeaders());

      final HotelEvent event = message.getPayload();
      if (event.getEventType().toString().endsWith("Deleted")) {
        if (event.getState() != null) {
          throw new IllegalArgumentException("Deleted Hotel event must not contain state");
        }
        this.deleteHotelDataCommand.deleteHotelData(UUID.fromString(event.getAggregateId().toString()));
      } else {
        final com.hotel.event.v1.HotelState state = event.getState();
        if (state == null) {
          throw new IllegalArgumentException("Hotel event must contain state: " + event.getEventType());
        }
        final Hotel hotel = Hotel.builder()
            .id(UUID.fromString(state.getId().toString()))
            .version(event.getVersion())
            .name(state.getName().toString())
            .address(state.getAddress().toString())
            .city(state.getCity().toString())
            .state(state.getState().toString())
            .country(state.getCountry().toString())
            .postalCode(state.getPostalCode().toString())
            .build();
        this.createHotelDataCommand.createHotelData(hotel);
      }

      log.info("{}: {}", message.getHeaders().get(EVENT_TYPE), event);
    };
  }

}
