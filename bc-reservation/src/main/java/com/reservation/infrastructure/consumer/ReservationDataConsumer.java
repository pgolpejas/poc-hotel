package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;

import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Consumer;

import com.reservation.domain.model.AggregatedReservation.Reservation;
import com.reservation.domain.model.Hotel;
import com.reservation.domain.usecase.CreateReservationDataCommand;
import com.reservation.domain.usecase.DeleteReservationDataCommand;
import com.reservation.event.v1.ReservationEvent;
import com.reservation.event.v1.ReservationState;
import com.hotel.inbox.InboxConsumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class ReservationDataConsumer {

  private final CreateReservationDataCommand createReservationDataCommand;

  private final DeleteReservationDataCommand deleteReservationDataCommand;

  @Bean
  @InboxConsumer(consumerId = "group-reservation-consumer")
  public Consumer<Message<ReservationEvent>> handleReservation() {
    return message -> {
      log.info("[EVENT-INPUT-HEADER-RECEIVED]: {}", message.getHeaders());

      final ReservationEvent event = message.getPayload();
      if (event.getEventType().toString().endsWith("Deleted")) {
        if (event.getState() != null) {
          throw new IllegalArgumentException("Deleted Reservation event must not contain state");
        }
        this.deleteReservationDataCommand.deleteReservationData(UUID.fromString(event.getAggregateId().toString()));
      } else {
        final ReservationState state = event.getState();
        if (state == null) {
          throw new IllegalArgumentException("Reservation event must contain state: " + event.getEventType());
        }
        final Reservation reservation = Reservation.builder()
            .id(UUID.fromString(requireValue(state.getId(), "id")))
            .hotel(Hotel.builder()
                .id(UUID.fromString(requireValue(state.getHotelId(), "hotelId")))
                .build())
            .roomTypeId(state.getRoomTypeId())
            .guestId(UUID.fromString(requireValue(state.getGuestId(), "guestId")))
            .start(LocalDate.parse(requireValue(state.getStart(), "start")))
            .end(LocalDate.parse(requireValue(state.getEnd(), "end")))
            .status(state.getStatus() == null ? null : state.getStatus().toString())
            .build();
        this.createReservationDataCommand.createReservationData(reservation);
      }

      log.info("{}: {}", message.getHeaders().get(EVENT_TYPE), event);
    };
  }

  private static String requireValue(final CharSequence value, final String field) {
    if (value == null) {
      throw new IllegalArgumentException("Reservation event state must contain " + field);
    }
    return value.toString();
  }

}
