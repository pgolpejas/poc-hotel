package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

import com.roomTypeInventory.event.v1.RoomTypeInventoryEvent;
import com.hotel.inbox.InboxConsumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

@Component
@Slf4j
@RequiredArgsConstructor
public class RoomTypeInventoryDataConsumer {

  @Bean
  @InboxConsumer(consumerId = "group-roomTypeInventory-consumer")
  public Consumer<Message<RoomTypeInventoryEvent>> handleRoomTypeInventory() {
    return message -> {
      final RoomTypeInventoryEvent event = message.getPayload();
      log.info("[EVENT-INPUT-HEADER-RECEIVED]: {}", message.getHeaders());
      log.info("{}: {}", message.getHeaders().get(EVENT_TYPE), event);
    };
  }

}
