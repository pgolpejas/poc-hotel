package com.reservation.infrastructure.producer;

import com.hotel.core.domain.ddd.AggregateDomainEvent;
import com.hotel.core.domain.ddd.AggregateFieldChange;
import com.hotel.core.domain.ddd.DomainEvent;
import com.hotel.core.application.port.out.DomainEventPublisher;
import com.reservation.domain.event.ReservationState;
import com.reservation.domain.event.RoomTypeInventoryState;
import com.reservation.event.v1.ReservationEvent;
import com.reservation.event.v1.ReservationFieldChange;
import com.roomTypeInventory.event.v1.RoomTypeInventoryEvent;
import com.roomTypeInventory.event.v1.RoomTypeInventoryFieldChange;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KafkaAggregateEventPublisher implements DomainEventPublisher {

  private static final String RESERVATION_BINDING = "reservation-out-0";
  private static final String INVENTORY_BINDING = "roomTypeInventory-out-0";
  private static final String SCHEMA_VERSION = "1";

  private final StreamBridge streamBridge;

  @Override
  public void publish(final DomainEvent domainEvent) {
    if (!(domainEvent instanceof AggregateDomainEvent<?> event)) {
      throw new IllegalArgumentException("Unsupported reservation event: " + domainEvent.getClass().getName());
    }
    switch (event.entityType()) {
      case "Reservation" -> this.publishReservation(event);
      case "RoomTypeInventory" -> this.publishInventory(event);
      default -> throw new IllegalArgumentException("Unsupported reservation aggregate: " + event.entityType());
    }
  }

  private void publishReservation(final AggregateDomainEvent<?> event) {
    final ReservationState state = this.requireState(event, ReservationState.class);
    final ReservationEvent payload = ReservationEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(this.reservationChanges(event.changes()))
        .setTraits(this.traits(event.traits()))
        .setState(state == null ? null : com.reservation.event.v1.ReservationState.newBuilder()
            .setId(state.id())
            .setHotelId(state.hotelId())
            .setRoomTypeId(state.roomTypeId())
            .setGuestId(state.guestId())
            .setStart(state.start())
            .setEnd(state.end())
            .setStatus(state.status())
            .build())
        .build();
    this.send(RESERVATION_BINDING, event, payload);
  }

  private void publishInventory(final AggregateDomainEvent<?> event) {
    final RoomTypeInventoryState state = this.requireState(event, RoomTypeInventoryState.class);
    final RoomTypeInventoryEvent payload = RoomTypeInventoryEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(this.inventoryChanges(event.changes()))
        .setTraits(this.traits(event.traits()))
        .setState(state == null ? null : com.roomTypeInventory.event.v1.RoomTypeInventoryState.newBuilder()
            .setId(state.id())
            .setHotelId(state.hotelId())
            .setRoomTypeId(state.roomTypeId())
            .setDate(state.date())
            .setTotalInventory(state.totalInventory())
            .setTotalReserved(state.totalReserved())
            .build())
        .build();
    this.send(INVENTORY_BINDING, event, payload);
  }

  private List<ReservationFieldChange> reservationChanges(final List<AggregateFieldChange> changes) {
    return changes.stream().map(change -> ReservationFieldChange.newBuilder()
        .setField(change.field())
        .setOldValue(change.oldValue())
        .setNewValue(change.newValue())
        .build()).toList();
  }

  private List<RoomTypeInventoryFieldChange> inventoryChanges(final List<AggregateFieldChange> changes) {
    return changes.stream().map(change -> RoomTypeInventoryFieldChange.newBuilder()
        .setField(change.field())
        .setOldValue(change.oldValue())
        .setNewValue(change.newValue())
        .build()).toList();
  }

  private Map<CharSequence, CharSequence> traits(final Map<String, String> traits) {
    if (traits == null) {
      return Map.of();
    }
    final Map<CharSequence, CharSequence> converted = new HashMap<>();
    converted.putAll(traits);
    return converted;
  }

  private void send(final String binding, final AggregateDomainEvent<?> event, final Object payload) {
    final Message<Object> message = MessageBuilder.withPayload(payload)
        .setHeader(KafkaHeaders.KEY, event.aggregateId())
        .setHeader("event_type", event.eventType())
        .setHeader("entity_type", event.entityType())
        .setHeader("event_id", event.eventId())
        .setHeader("occurred_on", DateTimeFormatter.ISO_INSTANT.format(event.occurredOn()))
        .setHeader("schema_version", SCHEMA_VERSION)
        .build();
    // scs-outbox captures included bindings and stops channel propagation, so send() returns false on successful capture.
    this.streamBridge.send(binding, message);
  }

  private <S> S requireState(final AggregateDomainEvent<?> event, final Class<S> stateType) {
    if (event.state() == null && event.eventType().endsWith("Deleted")) {
      return null;
    }
    if (!stateType.isInstance(event.state())) {
      throw new IllegalArgumentException("Invalid state for event " + event.eventType());
    }
    return stateType.cast(event.state());
  }
}
