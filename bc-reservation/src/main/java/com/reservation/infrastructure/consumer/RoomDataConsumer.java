package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

import java.util.function.Consumer;
import java.util.UUID;

import com.reservation.domain.model.Room;
import com.reservation.domain.usecase.DeleteRoomDataCommand;
import com.reservation.domain.usecase.CreateRoomDataCommand;
import com.hotel.inbox.InboxConsumer;
import com.room.event.v1.RoomEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@SuppressWarnings("java:S1135")
public class RoomDataConsumer {

  private final CreateRoomDataCommand createRoomDataCommand;

  private final DeleteRoomDataCommand deleteRoomDataCommand;

  /**
   * Handle room. TODO: Solve concurrency problem with the hotel
   *
   * @return the consumer
   */
  @Bean
  @InboxConsumer(consumerId = "group-reservation-room-projection")
  public Consumer<Message<RoomEvent>> handleRoom() {
    return message -> {
      log.info("[DATA-INPUT-HEADER-RECEIVED]: {}", message.getHeaders());

      final RoomEvent event = message.getPayload();
      if (event.getEventType().toString().endsWith("Deleted")) {
        if (event.getState() != null) {
          throw new IllegalArgumentException("Deleted Room event must not contain state");
        }
        final UUID hotelId = this.hotelIdFromTraits(event);
        this.deleteRoomDataCommand.deleteRoomData(
            UUID.fromString(event.getAggregateId().toString()), hotelId);
      } else {
        final com.room.event.v1.RoomState state = event.getState();
        if (state == null) {
          throw new IllegalArgumentException("Room event must contain state: " + event.getEventType());
        }
        final Room room = Room.builder()
            .id(UUID.fromString(state.getId().toString()))
            .version(event.getVersion())
            .roomTypeId(state.getRoomTypeId())
            .name(state.getName() == null ? null : state.getName().toString())
            .floor(state.getFloor())
            .roomNumber(state.getRoomNumber().toString())
            .available(state.getAvailable())
            .build();
        this.createRoomDataCommand.createRoomData(room, UUID.fromString(state.getHotelId().toString()));
      }

      log.info("{}: {}", message.getHeaders().get(EVENT_TYPE), event);
    };
  }

  private UUID hotelIdFromTraits(final RoomEvent event) {
    if (event.getTraits() != null) {
      for (final var trait : event.getTraits().entrySet()) {
        if ("hotelId".equals(trait.getKey().toString())) {
          return UUID.fromString(trait.getValue().toString());
        }
      }
    }
    throw new IllegalArgumentException("Deleted Room event must include hotelId trait");
  }
}
