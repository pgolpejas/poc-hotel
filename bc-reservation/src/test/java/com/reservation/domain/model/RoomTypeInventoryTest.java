package com.reservation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.hotel.core.domain.ddd.Metadata;
import com.reservation.domain.error.InvalidRoomTypeInventoryError;
import com.reservation.domain.id.inventory.InventoryDate;
import com.reservation.domain.id.inventory.InventoryUnits;
import com.reservation.domain.id.inventory.RoomTypeInventoryId;
import com.reservation.domain.id.reservation.HotelRefId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for the immutable RoomTypeInventory aggregate (snapshot pattern). */
class RoomTypeInventoryTest {

  private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
  private static final String USER = "tester";
  private static final RoomTypeInventoryId ID =
      new RoomTypeInventoryId(UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828"));
  private static final HotelRefId HOTEL_ID =
      new HotelRefId(UUID.fromString("e1a97f69-7fa0-4301-b498-128d78860829"));
  private static final Integer ROOM_TYPE_ID = 10;
  private static final LocalDate DATE = LocalDate.of(2026, 1, 10);

  private static RoomTypeInventory createInventory() {
    return RoomTypeInventory.create(ID, new RoomTypeInventory.Details(HOTEL_ID, ROOM_TYPE_ID,
        new InventoryDate(DATE), new InventoryUnits(5), new InventoryUnits(1)), NOW, USER);
  }

  @Test
  @DisplayName("create builds inventory with created event, version 0 and metadata")
  void when_create_expect_aggregate_and_event() {
    final RoomTypeInventory inventory = createInventory();

    assertThat(inventory.id()).isEqualTo(ID);
    assertThat(inventory.hotelId()).isEqualTo(HOTEL_ID);
    assertThat(inventory.roomTypeId()).isEqualTo(ROOM_TYPE_ID);
    assertThat(inventory.totalInventory()).isEqualTo(5L);
    assertThat(inventory.totalReserved()).isEqualTo(1L);
    assertThat(inventory.version()).isZero();
    assertThat(inventory.metadata().createdAt()).isEqualTo(NOW);
    assertThat(inventory.getAggregateId()).hasToString(ID.value().toString());
    assertThat(inventory.domainEvents()).hasSize(1);
    assertThat(inventory.domainEvents().getFirst().getActionType())
        .isEqualTo("RoomTypeInventoryCreated");
  }

  @Test
  @DisplayName("restore builds inventory without events")
  void when_restore_expect_no_events() {
    final RoomTypeInventory inventory = RoomTypeInventory.restore(ID, 2,
        new RoomTypeInventory.Details(HOTEL_ID, ROOM_TYPE_ID, new InventoryDate(DATE),
            new InventoryUnits(3), new InventoryUnits(0)), Metadata.create(NOW, USER));

    assertThat(inventory.version()).isEqualTo(2);
    assertThat(inventory.totalInventory()).isEqualTo(3L);
    assertThat(inventory.domainEvents()).isEmpty();
  }

  @Test
  @DisplayName("restore rejects negative aggregate version")
  void when_restore_negative_version_expect_invalid_inventory_error() {
    assertThatThrownBy(() -> RoomTypeInventory.restore(ID, -1,
        new RoomTypeInventory.Details(HOTEL_ID, ROOM_TYPE_ID, new InventoryDate(DATE),
            new InventoryUnits(3), new InventoryUnits(0)), Metadata.create(NOW, USER)))
        .isInstanceOf(InvalidRoomTypeInventoryError.class)
        .hasMessageContaining("version can not be negative");
  }

  @Test
  @DisplayName("update with changes bumps version, emits Updated once")
  void when_update_expect_changed_aggregate_and_event() {
    final RoomTypeInventory inventory = createInventory();

    final RoomTypeInventory updated = inventory
        .update(new InventoryUnits(7), new InventoryUnits(2), NOW.plusSeconds(1), USER)
        .orElseThrow();

    assertThat(updated.version()).isEqualTo(1);
    assertThat(updated.totalInventory()).isEqualTo(7L);
    assertThat(updated.totalReserved()).isEqualTo(2L);
    assertThat(updated.metadata().updatedAt()).isEqualTo(NOW.plusSeconds(1));
    assertThat(updated.domainEvents()).hasSize(1);
    assertThat(updated.domainEvents().getFirst().getActionType())
        .isEqualTo("RoomTypeInventoryUpdated");
  }

  @Test
  @DisplayName("RoomTypeInventory update without changes is a no-op returning empty")
  void when_update_same_values_expect_empty() {
    final RoomTypeInventory inventory = createInventory();

    assertThat(inventory.update(new InventoryUnits(5), new InventoryUnits(1), NOW.plusSeconds(1),
        USER)).isEmpty();
    assertThat(inventory.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("RoomTypeInventory update changing only one unit emits event")
  void when_update_partial_fields_expect_event() {
    final RoomTypeInventory inventory = createInventory();

    assertThat(inventory.update(new InventoryUnits(6), new InventoryUnits(1), NOW.plusSeconds(1),
        USER)).isPresent();
    assertThat(inventory.update(new InventoryUnits(5), new InventoryUnits(2), NOW.plusSeconds(1),
        USER)).isPresent();
  }

  @Test
  @DisplayName("reserveOne decrements inventory and increments reserved")
  void when_reserve_one_expect_units_moved() {
    final RoomTypeInventory reserved = createInventory().reserveOne(NOW.plusSeconds(1), USER)
        .orElseThrow();

    assertThat(reserved.totalInventory()).isEqualTo(4L);
    assertThat(reserved.totalReserved()).isEqualTo(2L);
    assertThat(reserved.domainEvents().getFirst().getActionType())
        .isEqualTo("RoomTypeInventoryUpdated");
  }

  @Test
  @DisplayName("releaseOne increments inventory and decrements reserved")
  void when_release_one_expect_units_returned() {
    final RoomTypeInventory released = createInventory().releaseOne(NOW.plusSeconds(1), USER)
        .orElseThrow();

    assertThat(released.totalInventory()).isEqualTo(6L);
    assertThat(released.totalReserved()).isZero();
  }

  @Test
  @DisplayName("delete marks deleted, emits Deleted once, second time no-op")
  void when_delete_expect_event_once() {
    final RoomTypeInventory inventory = createInventory();

    final RoomTypeInventory deleted = inventory.delete(NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(deleted.metadata().isDeleted()).isTrue();
    assertThat(deleted.domainEvents().getFirst().getActionType())
        .isEqualTo("RoomTypeInventoryDeleted");
    assertThat(deleted.delete(NOW.plusSeconds(2), USER)).isEmpty();
  }

  @Test
  @DisplayName("InventoryUnits: negative invalid")
  void when_negative_units_expect_error() {
    assertThatThrownBy(() -> new InventoryUnits(-1)).isInstanceOf(Exception.class);
    assertThat(new InventoryUnits(0).value()).isZero();
  }

  @Test
  @DisplayName("InventoryDate holds local date")
  void when_inventory_date_expect_value_kept() {
    assertThat(new InventoryDate(DATE).value()).isEqualTo(DATE);
  }
}
