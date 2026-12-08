package com.hotel.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import com.hotel.core.domain.ddd.InvalidValueObjectError;
import com.hotel.core.domain.ddd.Metadata;
import com.hotel.domain.error.InvalidRoomError;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.room.RoomFloor;
import com.hotel.domain.id.room.RoomId;
import com.hotel.domain.id.room.RoomName;
import com.hotel.domain.id.room.RoomNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for the immutable Room aggregate (snapshot pattern). */
class RoomTest {

  private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
  private static final String USER = "tester";
  private static final RoomId ID = new RoomId(UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828"));
  private static final HotelId HOTEL = new HotelId(UUID.fromString("e1a97f69-7fa0-4301-b498-128d78860829"));

  private static Room createRoom() {
    return Room.create(ID, new Room.Details(10, HOTEL, new RoomName("Room 101"),
        new RoomFloor(2), new RoomNumber("101A"), true), NOW, USER);
  }

  private static String repeat(final char c, final int len) {
    return String.valueOf(c).repeat(len);
  }

  @Test
  @DisplayName("create builds room with created event, version 0 and metadata")
  void when_create_expect_aggregate_and_event() {
    final Room room = createRoom();

    assertThat(room.id()).isEqualTo(ID);
    assertThat(room.hotelId()).isEqualTo(HOTEL);
    assertThat(room.available()).isTrue();
    assertThat(room.metadata().createdAt()).isEqualTo(NOW);
    assertThat(room.domainEvents()).hasSize(1);
    assertThat(room.domainEvents().getFirst().getActionType()).isEqualTo("RoomCreated");
  }

  @Test
  @DisplayName("restore builds room without events")
  void when_restore_expect_no_events() {
    final Room room = Room.restore(ID, 4, new Room.Details(10, HOTEL, new RoomName("Restored"),
        new RoomFloor(3), new RoomNumber("200B"), false), Metadata.create(NOW, USER));

    assertThat(room.version()).isEqualTo(4);
    assertThat(room.domainEvents()).isEmpty();
  }

  @Test
  @DisplayName("update all-same is a no-op returning empty without events")
  void when_update_noop_expect_empty() {
    final Room room = createRoom();
    assertThat(room.update(new RoomName("Room 101"), new RoomFloor(2), new RoomNumber("101A"),
        NOW.plusSeconds(1), USER)).isEmpty();
    assertThat(room.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("update can change availability without changing room details")
  void when_update_availability_only_expect_event() {
    final Room room = createRoom();

    final Room unavailable = room.update(new RoomName("Room 101"), new RoomFloor(2),
        new RoomNumber("101A"), false, NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(unavailable.available()).isFalse();
    assertThat(unavailable.version()).isEqualTo(1);
    assertThat(unavailable.domainEvents().getFirst().getActionType()).isEqualTo("RoomUpdated");
  }

  @Test
  @DisplayName("update supports an optional absent name")
  void when_update_unnamed_room_without_changes_expect_empty() {
    final Room room = Room.create(ID, new Room.Details(10, HOTEL, null,
        new RoomFloor(2), new RoomNumber("101A"), true), NOW, USER);

    assertThat(room.update(null, new RoomFloor(2), new RoomNumber("101A"),
        NOW.plusSeconds(1), USER)).isEmpty();
  }

  @Test
  @DisplayName("create rejects missing required aggregate state with a typed error")
  void when_create_without_hotel_expect_invalid_room_error() {
    assertThatThrownBy(() -> Room.create(ID, new Room.Details(10, null, null,
        new RoomFloor(2), new RoomNumber("101A"), true), NOW, USER))
        .isInstanceOf(InvalidRoomError.class)
        .hasMessageContaining("hotelId can not be null");
  }

  @Test
  @DisplayName("update changing only name, only floor+name, etc emits events")
  void when_update_each_field_expect_event_each_time() {
    final Room room = createRoom();

    assertThat(room.update(new RoomName("Only name"), new RoomFloor(2), new RoomNumber("101A"),
        NOW.plusSeconds(1), USER)).isPresent();
    assertThat(room.update(new RoomName("Room 101"), new RoomFloor(3), new RoomNumber("101B"),
        NOW.plusSeconds(1), USER)).isPresent();
    assertThat(room.update(new RoomName("Room 101"), new RoomFloor(-5), new RoomNumber("999Z"),
        NOW.plusSeconds(1), USER)).isPresent();
  }

  @Test
  @DisplayName("update floor alone is rejected")
  void when_update_floor_only_expect_error() {
    final Room room = createRoom();

    assertThatThrownBy(() -> room.update(new RoomName("Room 101"), new RoomFloor(-5),
        new RoomNumber("101A"), NOW.plusSeconds(1), USER)).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("update with changes returns new instance version+1 and RoomUpdated event")
  void when_update_expect_new_instance() {
    final Room room = createRoom();

    final Room updated = room.update(new RoomName("Updated"), new RoomFloor(5),
        new RoomNumber("101A"), NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(updated).isNotSameAs(room);
    assertThat(updated.name().value()).isEqualTo("Updated");
    assertThat(updated.floor().value()).isEqualTo(5);
    assertThat(updated.version()).isEqualTo(1);
    assertThat(updated.domainEvents()).hasSize(1);
    assertThat(updated.domainEvents().getFirst().getActionType()).isEqualTo("RoomUpdated");
  }

  @Test
  @DisplayName("markAvailable no-op when already available")
  void when_mark_available_noop_expect_empty() {
    final Room room = createRoom();
    assertThat(room.markAvailable(NOW.plusSeconds(1), USER)).isEmpty();
  }

  @Test
  @DisplayName("markUnavailable returns new instance with RoomUpdated event")
  void when_mark_unavailable_expect_event() {
    final Room room = createRoom();

    final Room unavailable = room.markUnavailable(NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(unavailable.available()).isFalse();
    assertThat(unavailable.version()).isEqualTo(1);
    assertThat(unavailable.domainEvents().getFirst().getActionType()).isEqualTo("RoomUpdated");
  }

  @Test
  @DisplayName("delete emits RoomDeleted once, second time no-op")
  void when_delete_expect_event_once() {
    final Room room = createRoom();

    final Room deleted = room.delete(NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(deleted.metadata().isDeleted()).isTrue();
    assertThat(deleted.domainEvents().getFirst().getActionType()).isEqualTo("RoomDeleted");
    assertThat(deleted.delete(NOW.plusSeconds(2), USER)).isEmpty();
  }

  @Test
  @DisplayName("RoomNumber required, max 5")
  void when_invalid_room_number_expect_error() {
    assertThatThrownBy(() -> new RoomNumber(null)).isInstanceOf(Exception.class);
    assertThatThrownBy(() -> new RoomNumber(repeat('r', 6))).isInstanceOf(Exception.class);
    assertThat(new RoomNumber("101AA").value()).hasSize(5);
  }

  @Test
  @DisplayName("RoomFloor bounds: -10 ok, -11 error")
  void when_floor_bounds_expect_enforced() {
    assertThat(new RoomFloor(-10).value()).isEqualTo(-10);
    assertThatThrownBy(() -> new RoomFloor(-11))
        .isInstanceOf(InvalidValueObjectError.class)
        .hasMessageContaining("floor can not be less than -10");
  }

  @Test
  @DisplayName("RoomName optional, max 100")
  void when_room_name_expect_optional_and_size() {
    assertThat(new RoomName(null).value()).isNull();
    assertThatThrownBy(() -> new RoomName(repeat('n', 101))).isInstanceOf(Exception.class);
  }
}
