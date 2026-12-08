package com.hotel.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import com.hotel.core.domain.ddd.Metadata;
import com.hotel.core.domain.ddd.InvalidValueObjectError;
import com.hotel.domain.error.InvalidHotelError;
import com.hotel.domain.id.hotel.Address;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.hotel.HotelName;
import com.hotel.domain.id.hotel.HotelVersion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for the immutable Hotel aggregate (snapshot pattern). */
class HotelTest {

  private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
  private static final String USER = "tester";
  private static final HotelId ID =
      new HotelId(UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828"));

  private static Address validAddress() {
    return new Address("101 Madison Street", "California City", "CA", "USA", "90210");
  }

  private static Hotel createHotel() {
    return Hotel.create(ID, new HotelName("Hotel California"), validAddress(), NOW, USER);
  }

  private static String repeat(final char c, final int len) {
    return String.valueOf(c).repeat(len);
  }

  @Test
  @DisplayName("create builds hotel with created event, initial version and metadata")
  void when_create_expect_aggregate_and_event() {
    final Hotel hotel = createHotel();

    assertThat(hotel.id()).isEqualTo(ID);
    assertThat(hotel.name().value()).isEqualTo("Hotel California");
    assertThat(hotel.address().street()).isEqualTo("101 Madison Street");
    assertThat(hotel.version().value()).isZero();
    assertThat(hotel.metadata().createdAt()).isEqualTo(NOW);
    assertThat(hotel.getAggregateId()).hasToString(ID.value().toString());
    assertThat(hotel.domainEvents()).hasSize(1);
    assertThat(hotel.domainEvents().getFirst().getActionType()).isEqualTo("HotelCreated");
  }

  @Test
  @DisplayName("restore builds hotel without events")
  void when_restore_expect_no_events() {
    final Hotel hotel = Hotel.restore(ID, new HotelVersion(4), new HotelName("Restored"),
        validAddress(), Metadata.create(NOW, USER));

    assertThat(hotel.version().value()).isEqualTo(4);
    assertThat(hotel.name().value()).isEqualTo("Restored");
    assertThat(hotel.domainEvents()).isEmpty();
  }

  @Test
  @DisplayName("rename bumps version, emits HotelUpdated once")
  void when_rename_expect_changed_aggregate_and_event() {
    final Hotel hotel = createHotel();

    final Hotel renamed = hotel.rename(new HotelName("Hotel Bel-Air"), NOW.plusSeconds(1), USER)
        .orElseThrow();

    assertThat(renamed.name().value()).isEqualTo("Hotel Bel-Air");
    assertThat(renamed.version().value()).isEqualTo(1);
    assertThat(renamed.metadata().updatedAt()).isEqualTo(NOW.plusSeconds(1));
    assertThat(renamed.domainEvents()).hasSize(1);
    assertThat(renamed.domainEvents().getFirst().getActionType()).isEqualTo("HotelUpdated");
  }

  @Test
  @DisplayName("same name rename is a no-op returning empty")
  void when_rename_same_name_expect_empty() {
    final Hotel hotel = createHotel();

    assertThat(hotel.rename(new HotelName("Hotel California"), NOW.plusSeconds(1), USER))
        .isEmpty();
    assertThat(hotel.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("updateAddress bumps version, emits HotelUpdated once")
  void when_update_address_expect_changed_aggregate_and_event() {
    final Hotel hotel = createHotel();

    final Hotel moved = hotel
        .updateAddress(new Address("2 Ocean Drive", "Malibu", "CA", "USA", "90265"),
            NOW.plusSeconds(1), USER)
        .orElseThrow();

    assertThat(moved.address().street()).isEqualTo("2 Ocean Drive");
    assertThat(moved.version().value()).isEqualTo(1);
    assertThat(moved.domainEvents()).hasSize(1);
    assertThat(moved.domainEvents().getFirst().getActionType()).isEqualTo("HotelUpdated");
  }

  @Test
  @DisplayName("same address update is a no-op returning empty")
  void when_update_address_same_expect_empty() {
    final Hotel hotel = createHotel();

    assertThat(hotel.updateAddress(validAddress(), NOW.plusSeconds(1), USER)).isEmpty();
  }

  @Test
  @DisplayName("delete marks deleted, emits HotelDeleted once, second time no-op")
  void when_delete_expect_event_once() {
    final Hotel hotel = createHotel();

    final Hotel deleted = hotel.delete(NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(deleted.metadata().isDeleted()).isTrue();
    assertThat(deleted.domainEvents().getFirst().getActionType()).isEqualTo("HotelDeleted");
    assertThat(deleted.delete(NOW.plusSeconds(2), USER)).isEmpty();
  }

  @Test
  @DisplayName("HotelName required, max 100")
  void when_invalid_name_expect_error() {
    assertThatThrownBy(() -> new HotelName(null)).isInstanceOf(InvalidValueObjectError.class);
    assertThatThrownBy(() -> new HotelName(repeat('n', 101))).isInstanceOf(Exception.class);
    assertThat(new HotelName(repeat('n', 100)).value()).hasSize(100);
  }

  @Test
  @DisplayName("create rejects missing required aggregate state with a typed error")
  void when_create_without_name_expect_invalid_hotel_error() {
    assertThatThrownBy(() -> Hotel.create(ID, null, validAddress(), NOW, USER))
        .isInstanceOf(InvalidHotelError.class)
        .hasMessageContaining("name can not be null");
  }

  @Test
  @DisplayName("Address maxSize boundaries")
  void when_invalid_address_expect_error() {
    assertThatThrownBy(() -> new Address(repeat('s', 201), "c", "st", "co", "pc"))
        .isInstanceOf(Exception.class);
    assertThatThrownBy(() -> new Address("s", repeat('c', 101), "st", "co", "pc"))
        .isInstanceOf(Exception.class);
    assertThatThrownBy(() -> new Address("s", "c", repeat('t', 101), "co", "pc"))
        .isInstanceOf(Exception.class);
    assertThatThrownBy(() -> new Address("s", "c", "st", repeat('o', 101), "pc"))
        .isInstanceOf(Exception.class);
    assertThatThrownBy(() -> new Address("s", "c", "st", "co", repeat('p', 11)))
        .isInstanceOf(Exception.class);
    assertThat(new Address(repeat('s', 200), repeat('c', 100), repeat('t', 100),
        repeat('o', 100), repeat('p', 10)).postalCode()).hasSize(10);
  }

  @Test
  @DisplayName("HotelVersion initial is 0 and next overflows at max")
  void when_version_boundaries_expect_enforced() {
    assertThat(HotelVersion.initial().value()).isZero();

    final HotelVersion max = new HotelVersion(Integer.MAX_VALUE);
    assertThatThrownBy(max::next).isInstanceOf(Exception.class);
    assertThat(new HotelVersion(0).next().value()).isEqualTo(1);
  }
}
