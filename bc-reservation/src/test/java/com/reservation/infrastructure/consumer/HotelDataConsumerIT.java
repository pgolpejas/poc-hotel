package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.hotel.core.domain.dto.PaginationResponse;
import com.hotel.event.v1.HotelEvent;
import com.reservation.domain.dto.AggregatedReservationCriteria;
import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.model.Room;
import com.reservation.domain.repository.AggregatedReservationRepository;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.infrastructure.repository.entity.HotelEntity;
import com.reservation.infrastructure.repository.redis.HotelRedisRepository;
import com.reservation.utils.BaseITTest;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.jdbc.Sql;

class HotelDataConsumerIT extends BaseITTest {

  private static final UUID HOTEL_ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");

  @Autowired
  @Qualifier("handleHotel")
  private Consumer<Message<HotelEvent>> handleHotel;

  @Autowired
  private HotelRedisRepository hotelRedisRepository;

  @Autowired
  private RoomRepository roomRepository;

  @Autowired
  private AggregatedReservationRepository aggregatedReservationRepository;

  @Test
  void when_hotel_event_and_hotel_missing_then_upsert_projection() {
    this.cleanRedis();
    final HotelEvent event = hotelEvent("HotelCreated", hotelState());

    this.handleHotel.accept(message(event));

    this.validateAddedHotelToHotelInRedis(event);
    assertThat(this.findReservations().data()).isEmpty();
  }

  @Test
  void when_hotel_event_and_hotel_exists_then_update_projection() {
    this.cleanRedis();
    this.hotelRedisRepository.save(HotelEntity.builder().id(HOTEL_ID).build());
    final HotelEvent event = hotelEvent("HotelUpdated", hotelState());

    this.handleHotel.accept(message(event));

    this.validateAddedHotelToHotelInRedis(event);
    assertThat(this.findReservations().data()).isEmpty();
  }

  @Test
  @Sql({"/sql/aggregated-reservation/single_without_hotel_data.sql"})
  void when_hotel_arrives_after_room_and_reservation_events_then_complete_the_projection() {
    this.cleanRedis();
    final UUID roomId = UUID.randomUUID();
    this.roomRepository.save(Room.builder().id(roomId).roomTypeId(2).roomNumber("101").build(), HOTEL_ID);
    final HotelEvent event = hotelEvent("HotelUpdated", hotelState());

    this.handleHotel.accept(message(event));

    this.validateAddedHotelToHotelInRedis(event);
    assertThat(this.findReservations().data()).hasSize(1);
    assertThat(this.findReservations().data().getFirst().getReservation().hotel().rooms())
        .extracting(Room::id)
        .containsExactly(roomId);
  }

  @Test
  void when_hotel_deleted_then_remove_projection() {
    this.cleanRedis();
    this.hotelRedisRepository.save(HotelEntity.builder().id(HOTEL_ID).build());

    this.handleHotel.accept(message(hotelEvent("HotelDeleted", null)));

    assertThat(this.hotelRedisRepository.findById(HOTEL_ID)).isEmpty();
  }

  private void cleanRedis() {
    this.hotelRedisRepository.deleteAll();
    this.roomRepository.deleteByHotelId(HOTEL_ID);
    assertThat(this.hotelRedisRepository.findAll()).isEmpty();
  }

  private PaginationResponse<AggregatedReservation> findReservations() {
    return this.aggregatedReservationRepository.searchBySelection(AggregatedReservationCriteria.builder()
        .hotelIds(Set.of(HOTEL_ID))
        .page(0)
        .limit(-1)
        .sortDirection("ASC")
        .sortBy("start_date")
        .build());
  }

  private static com.hotel.event.v1.HotelState hotelState() {
    return com.hotel.event.v1.HotelState.newBuilder()
        .setId(HOTEL_ID.toString())
        .setName("Hotel 1")
        .setAddress("Address 1")
        .setCity("City 1")
        .setCountry("Country 1")
        .setPostalCode("Postal Code 1")
        .setState("State 1")
        .build();
  }

  private static HotelEvent hotelEvent(final String eventType, final com.hotel.event.v1.HotelState state) {
    return HotelEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType(eventType)
        .setAggregateId(HOTEL_ID.toString())
        .setOccurredOn(Instant.parse("2026-12-07T10:15:30Z"))
        .setTriggeredBy("service:test")
        .setVersion(1)
        .setChanges(List.of())
        .setState(state)
        .build();
  }

  private static @NotNull Message<HotelEvent> message(final HotelEvent event) {
    final Map<String, Object> headers = new HashMap<>();
    headers.put(EVENT_TYPE, event.getEventType().toString());
    return MessageBuilder.withPayload(event).copyHeaders(headers).build();
  }

  private void validateAddedHotelToHotelInRedis(final HotelEvent event) {
    final Optional<HotelEntity> optHotelEntity = this.hotelRedisRepository.findById(HOTEL_ID);
    assertThat(optHotelEntity).isPresent();
    final HotelEntity hotelEntity = optHotelEntity.get();
    final com.hotel.event.v1.HotelState state = event.getState();
    assertThat(hotelEntity.getCity()).isEqualTo(state.getCity().toString());
    assertThat(hotelEntity.getCountry()).isEqualTo(state.getCountry().toString());
    assertThat(hotelEntity.getPostalCode()).isEqualTo(state.getPostalCode().toString());
    assertThat(hotelEntity.getAddress()).isEqualTo(state.getAddress().toString());
    assertThat(hotelEntity.getId()).isEqualTo(HOTEL_ID);
    assertThat(hotelEntity.getName()).isEqualTo(state.getName().toString());
    assertThat(hotelEntity.getVersion()).isEqualTo(event.getVersion());
    assertThat(hotelEntity.getState()).isEqualTo(state.getState().toString());
  }
}
