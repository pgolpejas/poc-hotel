package com.hotel.infrastructure.consumer;

import com.room.event.v1.RoomEvent;
import com.hotel.inbox.InboxConsumer;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

@Component
@Slf4j
public class RoomDataConsumer {

  @Bean
  @InboxConsumer(consumerId = "group-room-consumer")
  public Consumer<Message<RoomEvent>> handleRoom() {
    return message -> {
      final RoomEvent event = message.getPayload();
      log.info("[EVENT-INPUT-HEADER-RECEIVED]: {}", message.getHeaders());
      log.info("{}: {}", message.getHeaders().get(EVENT_TYPE), event);
    };
  }
}
