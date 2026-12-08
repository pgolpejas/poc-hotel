package com.hotel.infrastructure.consumer;

import com.hotel.event.v1.HotelEvent;
import com.hotel.inbox.InboxConsumer;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

@Component
@Slf4j
public class HotelDataConsumer {

  @Bean
  @InboxConsumer(consumerId = "group-hotel-consumer")
  public Consumer<Message<HotelEvent>> handleHotel() {
    return message -> {
      final HotelEvent event = message.getPayload();
      log.info("[EVENT-INPUT-HEADER-RECEIVED]: {}", message.getHeaders());
      log.info("{}: {}", message.getHeaders().get(EVENT_TYPE), event);
    };
  }
}
