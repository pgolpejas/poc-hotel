package com.hotel.infrastructure.producer;

import com.hotel.core.domain.ddd.AggregateDomainEvent;
import com.hotel.core.domain.ddd.AggregateFieldChange;
import com.hotel.core.domain.ddd.DomainEvent;
import com.hotel.core.application.port.out.DomainEventPublisher;
import com.hotel.domain.event.HotelState;
import com.hotel.domain.event.RoomState;
import com.hotel.event.v1.HotelEvent;
import com.hotel.event.v1.HotelFieldChange;
import com.room.event.v1.RoomEvent;
import com.room.event.v1.RoomFieldChange;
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

  private static final String HOTEL_BINDING = "hotel-out-0";
  private static final String ROOM_BINDING = "room-out-0";
  private static final String SCHEMA_VERSION = "1";

  private final StreamBridge streamBridge;

  @Override
  public void publish(final DomainEvent domainEvent) {
    if (!(domainEvent instanceof AggregateDomainEvent<?> event)) {
      throw new IllegalArgumentException("Unsupported hotel event: " + domainEvent.getClass().getName());
    }
    switch (event.entityType()) {
      case "Hotel" -> this.publishHotel(event);
      case "Room" -> this.publishRoom(event);
      default -> throw new IllegalArgumentException("Unsupported hotel aggregate: " + event.entityType());
    }
  }

  private void publishHotel(final AggregateDomainEvent<?> event) {
    final HotelState state = this.requireState(event, HotelState.class);
    final HotelEvent payload = HotelEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(this.hotelChanges(event.changes()))
        .setTraits(this.traits(event.traits()))
        .setState(state == null ? null : com.hotel.event.v1.HotelState.newBuilder()
            .setId(state.id())
            .setName(state.name())
            .setAddress(state.address())
            .setCity(state.city())
            .setState(state.state())
            .setCountry(state.country())
            .setPostalCode(state.postalCode())
            .build())
        .build();
    this.send(HOTEL_BINDING, event, payload);
  }

  private void publishRoom(final AggregateDomainEvent<?> event) {
    final RoomState state = this.requireState(event, RoomState.class);
    final RoomEvent payload = RoomEvent.newBuilder()
        .setEventId(event.eventId())
        .setEventType(event.eventType())
        .setAggregateId(event.aggregateId())
        .setOccurredOn(event.occurredOn())
        .setTriggeredBy(event.triggeredBy())
        .setVersion(event.version())
        .setChanges(this.roomChanges(event.changes()))
        .setTraits(this.traits(event.traits()))
        .setState(state == null ? null : com.room.event.v1.RoomState.newBuilder()
            .setId(state.id())
            .setRoomTypeId(state.roomTypeId())
            .setHotelId(state.hotelId())
            .setName(state.name())
            .setFloor(state.floor())
            .setRoomNumber(state.roomNumber())
            .setAvailable(state.available())
            .build())
        .build();
    this.send(ROOM_BINDING, event, payload);
  }

  private List<HotelFieldChange> hotelChanges(final List<AggregateFieldChange> changes) {
    return changes.stream().map(change -> HotelFieldChange.newBuilder()
        .setField(change.field())
        .setOldValue(change.oldValue())
        .setNewValue(change.newValue())
        .build()).toList();
  }

  private List<RoomFieldChange> roomChanges(final List<AggregateFieldChange> changes) {
    return changes.stream().map(change -> RoomFieldChange.newBuilder()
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
