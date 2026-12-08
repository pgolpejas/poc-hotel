package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.hotel.core.domain.dto.PaginationResponse;
import com.reservation.domain.dto.AggregatedReservationCriteria;
import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.model.Room;
import com.reservation.domain.repository.AggregatedReservationRepository;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.infrastructure.repository.entity.HotelEntity;
import com.reservation.infrastructure.repository.redis.HotelRedisRepository;
import com.reservation.utils.BaseITTest;
import com.room.event.v1.RoomEvent;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.jdbc.Sql;

class RoomDataConsumerIT extends BaseITTest {

  private static final UUID HOTEL_ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");
  private static final UUID ROOM_ID = UUID.fromString("d2a97f69-7fa0-4301-b498-128d78860828");

  @Autowired
  @Qualifier("handleRoom")
  private Consumer<Message<RoomEvent>> handleRoom;

  @Autowired
  private HotelRedisRepository hotelRedisRepository;

  @Autowired
  private RoomRepository roomRepository;

  @Autowired
  private AggregatedReservationRepository aggregatedReservationRepository;

  @Test
  void when_room_event_and_hotel_does_not_exist_then_room_projection_is_kept() {
    this.cleanRedis();
    this.handleRoom.accept(message(roomEvent("RoomCreated", roomState(), null)));
    assertThat(this.hotelRedisRepository.findById(HOTEL_ID)).isEmpty();
    assertThat(this.roomRepository.findByHotelId(HOTEL_ID)).hasSize(1);
    assertThat(this.findReservations().data()).isEmpty();
  }

  @Test
  void when_room_event_and_hotel_exists_then_upsert_room_projection() {
    this.cleanRedis();
    this.addHotelToRedis();

    this.handleRoom.accept(message(roomEvent("RoomCreated", roomState(), null)));

    this.assertRoomStored();
    assertThat(this.findReservations().data()).isEmpty();
  }

  @Test
  @Sql({"/sql/aggregated-reservation/single_without_hotel_data.sql"})
  void when_room_event_and_reservations_exist_then_update_embedded_rooms() {
    this.cleanRedis();
    this.addHotelToRedis();

    this.handleRoom.accept(message(roomEvent("RoomUpdated", roomState(), null)));

    this.assertRoomStored();
    assertThat(this.findReservations().data()).hasSize(1);
    final var room = this.findReservations().data().getFirst().getReservation().hotel().rooms().getFirst();
    assertThat(room.id()).isEqualTo(ROOM_ID);
    assertThat(room.available()).isTrue();
    assertThat(room.name()).isEqualTo("Room 1");
    assertThat(room.roomNumber()).isEqualTo("101");
    assertThat(room.roomTypeId()).isEqualTo(2);
    final var mongoReservations = this.aggregatedReservationRepository.searchByMongo(
        AggregatedReservationCriteria.builder()
            .hotelIds(Set.of(HOTEL_ID))
            .from(java.time.LocalDate.of(2025, 5, 3))
            .to(java.time.LocalDate.of(2025, 6, 4))
            .page(0)
            .limit(-1)
            .sortDirection("ASC")
            .sortBy("start_date")
            .build());
    assertThat(mongoReservations.data()).hasSize(1);
    assertThat(mongoReservations.data().getFirst().getReservation().hotel().rooms())
        .extracting(com.reservation.domain.model.Room::id)
        .containsExactly(ROOM_ID);
  }

  @Test
  void when_room_deleted_then_remove_room_using_parent_id_trait() {
    this.cleanRedis();
    this.hotelRedisRepository.save(HotelEntity.builder().id(HOTEL_ID).build());
    this.roomRepository.save(Room.builder().id(ROOM_ID).roomTypeId(2).roomNumber("101").build(), HOTEL_ID);

    this.handleRoom.accept(message(roomEvent("RoomDeleted", null, Map.of("hotelId", HOTEL_ID.toString()))));

    assertThat(this.roomRepository.findByHotelId(HOTEL_ID)).isEmpty();
  }

  private void cleanRedis() {
    this.hotelRedisRepository.deleteAll();
    this.roomRepository.deleteByHotelId(HOTEL_ID);
    assertThat(this.hotelRedisRepository.findAll()).isEmpty();
  }

  private void addHotelToRedis() {
    this.hotelRedisRepository.save(HotelEntity.builder().id(HOTEL_ID).build());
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

  private static com.room.event.v1.RoomState roomState() {
    return com.room.event.v1.RoomState.newBuilder()
        .setId(ROOM_ID.toString())
        .setRoomTypeId(2)
        .setHotelId(HOTEL_ID.toString())
        .setName("Room 1")
        .setFloor(1)
        .setRoomNumber("101")
        .setAvailable(true)
        .build();
  }

  private static RoomEvent roomEvent(
      final String eventType, final com.room.event.v1.RoomState state, final Map<String, String> traits) {
    return RoomEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType(eventType)
        .setAggregateId(ROOM_ID.toString())
        .setOccurredOn(Instant.parse("2026-12-07T10:15:30Z"))
        .setTriggeredBy("service:test")
        .setVersion(1)
        .setChanges(List.of())
        .setTraits(traits == null ? null : toAvroTraits(traits))
        .setState(state)
        .build();
  }

  private static Map<CharSequence, CharSequence> toAvroTraits(final Map<String, String> traits) {
    final Map<CharSequence, CharSequence> converted = new HashMap<>();
    converted.putAll(traits);
    return converted;
  }

  private static @NotNull Message<RoomEvent> message(final RoomEvent event) {
    final Map<String, Object> headers = new HashMap<>();
    headers.put(EVENT_TYPE, event.getEventType().toString());
    return MessageBuilder.withPayload(event).copyHeaders(headers).build();
  }

  private void assertRoomStored() {
    final var rooms = this.roomRepository.findByHotelId(HOTEL_ID);
    assertThat(rooms).hasSize(1);
    final var room = rooms.getFirst();
    assertThat(room.roomTypeId()).isEqualTo(2);
    assertThat(room.id()).isEqualTo(ROOM_ID);
    assertThat(room.available()).isTrue();
    assertThat(room.name()).isEqualTo("Room 1");
    assertThat(room.roomNumber()).isEqualTo("101");
    assertThat(room.version()).isEqualTo(1);
  }
}
