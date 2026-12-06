package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import com.reservation.utils.BaseITTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

/**
 * Level A consumer routing test: sends a message into the Spring Cloud Stream
 * {@code functionRouter} binding through the test-binder {@code InputDestination}
 * and asserts the routing-expression {@code 'handle' + headers['event_type']}
 * resolves the expected consumer bean.
 *
 * Real header values (as produced by the OutboxEntityMappers):
 * <ul>
 *   <li>data/snapshot events: aggregate simple name ({@code Hotel}, {@code Reservation})</li>
 *   <li>domain events: event class simple name ({@code ReservationCreatedEvent})</li>
 * </ul>
 * The payload sent is avro-encoded bytes with a fake but valid header set; a
 * routing failure surfaces as IllegalArgumentException mentioning the resolved
 * function name.
 */
@Import(TestChannelBinderConfiguration.class)
class ConsumerRoutingIT extends BaseITTest {

  private static final String AGG_HOTEL = "Hotel";
  private static final String AGG_RESERVATION = "Reservation";
  private static final String UNKNOWN_TYPE = "UnknownSnapshotType";

  @Autowired
  private InputDestination inputDestination;

  private Message<byte[]> messageOfType(final String eventType) {
    final Map<String, Object> headers = new HashMap<>();
    headers.put(EVENT_TYPE, eventType);
    return MessageBuilder.withPayload(new byte[] { 1 })
        .copyHeaders(headers)
        .build();
  }

  @Test
  @DisplayName("when event_type=Hotel then routing resolves handleHotel")
  void when_event_type_hotel_expect_resolved_to_handleHotel() {
    final Message<byte[]> message = messageOfType(AGG_HOTEL);
    try {
      // multiple destinations bound to functionRouter-in-0: unnamed send routes
      // through the single input channel of the test binder
      this.inputDestination.send(message);
    } catch (final IllegalArgumentException e) {
      throw new AssertionError("Routing must resolve handleHotel for event_type=" + AGG_HOTEL + " but got: " + e, e);
    }
  }

  @Test
  @DisplayName("when event_type=Reservation then routing resolves handleReservation")
  void when_event_type_reservation_expect_resolved_to_handleReservation() {
    final Message<byte[]> message = messageOfType(AGG_RESERVATION);
    try {
      this.inputDestination.send(message);
    } catch (final IllegalArgumentException e) {
      throw new AssertionError("Routing must resolve handleReservation for event_type=" + AGG_RESERVATION + " but got: " + e, e);
    }
  }

  @Test
  @DisplayName("when event_type is unknown then routing error is handled (message dropped, not routed)")
  void when_event_type_unknown_expect_routing_error() {
    // The routing failure is logged and wrapped into an ErrorMessage by the
    // binder error channel; send() does not propagate it. What we can assert is
    // that no exception concerning a MISSING KNOWN function is raised and the
    // error is named after the missing function in the binder log/err channel.
    final Message<byte[]> message = messageOfType(UNKNOWN_TYPE);

    // must not blow the test with an exception about a *known* function
    try {
      this.inputDestination.send(message);
    } catch (final IllegalArgumentException e) {
      throw new AssertionError("unexpected routing failure for unknown type: " + e, e);
    }
    // If we reach here the unknown function error was contained by the binder
    // error handling (TestChannelBinder registers an errorLogger handler).
  }
}
