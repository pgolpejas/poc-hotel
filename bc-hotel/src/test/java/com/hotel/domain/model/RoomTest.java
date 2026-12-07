package com.hotel.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the Room aggregate invariants (pure domain). Boundary tests
 * for the validations so mutation testing has real assertions to kill mutants.
 */
class RoomTest {

  private static final UUID ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");
  private static final UUID HOTEL_ID = UUID.fromString("e1a97f69-7fa0-4301-b498-128d78860829");
  private static final int ROOM_TYPE_ID = 10;

  private static Room.RoomBuilder validRoom() {
    return Room.builder()
        .id(ID)
        .version(0)
        .roomTypeId(ROOM_TYPE_ID)
        .hotelId(HOTEL_ID)
        .name("Room 101")
        .floor(2)
        .roomNumber("101A")
        .available(true);
  }

  private static String repeat(final char c, final int len) {
    return String.valueOf(c).repeat(len);
  }

  @Test
  @DisplayName("when create with valid data then aggregate created and event registered")
  void when_create_expect_aggregate_and_event() {
    final Room room = Room.create(validRoom().build());

    assertThat(room.id()).isEqualTo(ID);
    assertThat(room.roomNumber()).isEqualTo("101A");
    assertThat(room.available()).isTrue();
    assertThat(room.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("when roomNumber null then error")
  void when_room_number_null_expect_error() {
    assertThatThrownBy(() -> validRoom().roomNumber(null).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when roomNumber exceeds 5 chars then error")
  void when_room_number_too_long_expect_error() {
    assertThatThrownBy(() -> validRoom().roomNumber(repeat('r', 6)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when roomNumber exactly 5 chars then ok")
  void when_room_number_exactly_max_expect_ok() {
    final Room room = Room.create(validRoom().roomNumber("101AA").build());
    assertThat(room.roomNumber()).hasSize(5);
  }

  @Test
  @DisplayName("when name exceeds 100 chars then error")
  void when_name_too_long_expect_error() {
    assertThatThrownBy(() -> validRoom().name(repeat('n', 101)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when floor below -10 then DomainError")
  void when_floor_negative_expect_domain_error() {
    assertThatThrownBy(() -> validRoom().floor(-11).build())
        .isInstanceOf(Exception.class)
        .hasMessageContaining("inventory");
  }

  @Test
  @DisplayName("when floor = -10 (boundary) then ok")
  void when_floor_boundary_expect_ok() {
    final Room room = Room.create(validRoom().floor(-10).build());
    assertThat(room.floor()).isEqualTo(-10);
  }

  @Test
  @DisplayName("when floor = -11 (boundary minus one) then error")
  void when_floor_boundary_lower_expect_error() {
    assertThatThrownBy(() -> validRoom().floor(-11).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when update with valid data then fields updated and event registered")
  void when_update_expect_fields_updated() {
    final Room room = Room.create(validRoom().build());
    room.update(validRoom().name("Updated Room").floor(5).build());

    assertThat(room.name()).isEqualTo("Updated Room");
    assertThat(room.floor()).isEqualTo(5);
    assertThat(room.domainEvents()).hasSize(2);
  }

  @Test
  @DisplayName("when delete then event registered")
  void when_delete_expect_event_registered() {
    final Room room = Room.create(validRoom().build());
    final int eventsBefore = room.domainEvents().size();
    room.delete();
    assertThat(room.domainEvents()).hasSize(eventsBefore + 1);
  }

  @Test
  @DisplayName("when RoomId constructed with value then value kept")
  void when_room_id_expect_value_kept() {
    assertThat(new RoomId(ID).value()).isEqualTo(ID);
  }

  @Test
  @DisplayName("when HotelId constructed with value then value kept")
  void when_hotel_id_expect_value_kept() {
    assertThat(new HotelId(HOTEL_ID).value()).isEqualTo(HOTEL_ID);
  }
}
