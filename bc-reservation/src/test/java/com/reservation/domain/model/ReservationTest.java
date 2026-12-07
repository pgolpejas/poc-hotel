package com.reservation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.hotel.core.domain.ddd.DomainError;
import com.reservation.domain.error.InvalidReservationError;
import com.hotel.core.domain.ddd.Metadata;
import com.reservation.domain.event.ReservationDomainEvent;
import com.reservation.domain.id.reservation.GuestId;
import com.reservation.domain.id.reservation.HotelRefId;
import com.reservation.domain.id.reservation.ReservationDates;
import com.reservation.domain.id.reservation.ReservationId;
import com.reservation.domain.id.reservation.ReservationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for the immutable Reservation aggregate (snapshot pattern). */
class ReservationTest {

  private static final Instant NOW = Instant.parse("2026-12-07T09:00:00Z");
  private static final String USER = "tester";
  private static final ReservationId ID =
      new ReservationId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828"));
  private static final HotelRefId HOTEL_ID =
      new HotelRefId(UUID.fromString("b1a97f69-7fa0-4301-b498-128d78860829"));
  private static final Integer ROOM_TYPE_ID = 10;
  private static final GuestId GUEST_ID =
      new GuestId(UUID.fromString("c1a97f69-7fa0-4301-b498-128d78860830"));

  private static Reservation createReservation() {
    return Reservation.create(ID, HOTEL_ID, ROOM_TYPE_ID, GUEST_ID,
        new ReservationDates(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 15)),
        new ReservationStatus("CONFIRMED"), NOW, USER);
  }

  @Test
  @DisplayName("create builds reservation with created event, version 0 and metadata")
  void when_create_expect_aggregate_and_event() {
    final Reservation reservation = createReservation();

    assertThat(reservation.id()).isEqualTo(ID);
    assertThat(reservation.hotelId()).isEqualTo(HOTEL_ID);
    assertThat(reservation.roomTypeId()).isEqualTo(ROOM_TYPE_ID);
    assertThat(reservation.guest()).isEqualTo(GUEST_ID);
    assertThat(reservation.dates().start()).isEqualTo(LocalDate.of(2026, 1, 10));
    assertThat(reservation.dates().end()).isEqualTo(LocalDate.of(2026, 1, 15));
    assertThat(reservation.status().value()).isEqualTo("CONFIRMED");
    assertThat(reservation.version()).isZero();
    assertThat(reservation.metadata().createdAt()).isEqualTo(NOW);
    assertThat(reservation.getAggregateId()).hasToString(ID.value().toString());
    assertThat(reservation.domainEvents()).hasSize(1);
    final var event = (ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst();
    assertThat(event.getActionType()).isEqualTo("ReservationCreated");
    assertThat(event.status()).isEqualTo("CONFIRMED");
    assertThat(event.version()).isZero();
  }

  @Test
  @DisplayName("create with null status keeps null in event payload")
  void when_create_null_status_expect_event_without_status() {
    final Reservation reservation = Reservation.create(ID, HOTEL_ID, ROOM_TYPE_ID, GUEST_ID,
        new ReservationDates(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 15)),
        null, NOW, USER);

    assertThat(reservation.status()).isNull();
    assertThat(reservation.domainEvents()).hasSize(1);
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).status()).isNull();
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).id()).isEqualTo(ID.value());
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).hotelId()).isEqualTo(HOTEL_ID.value());
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).roomTypeId()).isEqualTo(ROOM_TYPE_ID);
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).guestId()).isEqualTo(GUEST_ID.value());
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).start()).isEqualTo(LocalDate.of(2026, 1, 10));
    assertThat(((ReservationDomainEvent.ReservationCreatedEvent) reservation.domainEvents()
        .getFirst()).end()).isEqualTo(LocalDate.of(2026, 1, 15));
  }

  @Test
  @DisplayName("update changing only status emits event (status compared by value)")
  void when_update_only_status_expect_event() {
    final Reservation reservation = createReservation();

    final Reservation updated = reservation.update(ROOM_TYPE_ID, GUEST_ID, reservation.dates(),
        new ReservationStatus("CANCELLED"), NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(updated.status().value()).isEqualTo("CANCELLED");
    assertThat(updated.domainEvents().getFirst().getActionType()).isEqualTo("ReservationUpdated");
  }

  @Test
  @DisplayName("update with null status on non-null aggregate emits event")
  void when_update_to_null_status_expect_event() {
    final Reservation reservation = createReservation();

    final Reservation updated = reservation.update(ROOM_TYPE_ID, GUEST_ID, reservation.dates(),
        null, NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(updated.status()).isNull();
    assertThat(updated.domainEvents().getFirst().getActionType()).isEqualTo("ReservationUpdated");
  }

  @Test
  @DisplayName("update each field individually triggers the no-op guard correctly")
  void when_update_each_field_expect_event_each_time() {
    final Reservation reservation = createReservation();

    assertThat(reservation.update(11, GUEST_ID, reservation.dates(),
        new ReservationStatus("CONFIRMED"), NOW.plusSeconds(1), USER)).isPresent();
    assertThat(reservation.update(ROOM_TYPE_ID,
        new GuestId(UUID.randomUUID()), reservation.dates(),
        new ReservationStatus("CONFIRMED"), NOW.plusSeconds(1), USER)).isPresent();
    assertThat(reservation.update(ROOM_TYPE_ID, GUEST_ID,
        new ReservationDates(LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 15)),
        new ReservationStatus("CONFIRMED"), NOW.plusSeconds(1), USER)).isPresent();
  }

  @Test
  @DisplayName("restore builds reservation without events")
  void when_restore_expect_no_events() {
    final Reservation reservation = Reservation.restore(ID, 3, HOTEL_ID, ROOM_TYPE_ID, GUEST_ID,
        new ReservationDates(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 5)),
        new ReservationStatus("CANCELLED"), Metadata.create(NOW, USER));

    assertThat(reservation.version()).isEqualTo(3);
    assertThat(reservation.status().value()).isEqualTo("CANCELLED");
    assertThat(reservation.domainEvents()).isEmpty();
  }

  @Test
  @DisplayName("restore rejects missing required aggregate state")
  void when_restore_without_dates_expect_invalid_reservation_error() {
    assertThatThrownBy(() -> Reservation.restore(ID, 3, HOTEL_ID, ROOM_TYPE_ID, GUEST_ID,
        null, null, Metadata.create(NOW, USER)))
        .isInstanceOf(InvalidReservationError.class)
        .hasMessageContaining("dates can not be null");
  }

  @Test
  @DisplayName("update with changes bumps version, emits ReservationUpdated once")
  void when_update_expect_changed_aggregate_and_event() {
    final Reservation reservation = createReservation();

    final Reservation updated = reservation.update(11, GUEST_ID,
        new ReservationDates(LocalDate.of(2026, 1, 12), LocalDate.of(2026, 1, 16)),
        new ReservationStatus("CHECKED_IN"), NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(updated.version()).isEqualTo(1);
    assertThat(updated.roomTypeId()).isEqualTo(11);
    assertThat(updated.status().value()).isEqualTo("CHECKED_IN");

    assertThat(updated.metadata().updatedAt()).isEqualTo(NOW.plusSeconds(1));
    assertThat(updated.domainEvents()).hasSize(1);
    final var event = (ReservationDomainEvent.ReservationUpdatedEvent) updated.domainEvents()
        .getFirst();
    assertThat(event.getActionType()).isEqualTo("ReservationUpdated");
    assertThat(event.id()).isEqualTo(ID.value());
    assertThat(event.hotelId()).isEqualTo(HOTEL_ID.value());
    assertThat(event.roomTypeId()).isEqualTo(11);
    assertThat(event.guestId()).isEqualTo(GUEST_ID.value());
    assertThat(event.start()).isEqualTo(LocalDate.of(2026, 1, 12));
    assertThat(event.end()).isEqualTo(LocalDate.of(2026, 1, 16));
    assertThat(event.status()).isEqualTo("CHECKED_IN");
  }

  @Test
  @DisplayName("update without changes is a no-op returning empty")
  void when_update_same_values_expect_empty() {
    final Reservation reservation = createReservation();

    assertThat(reservation.update(ROOM_TYPE_ID, GUEST_ID, reservation.dates(),
        new ReservationStatus("CONFIRMED"), NOW.plusSeconds(1), USER)).isEmpty();
    assertThat(reservation.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("update with same values but null status on null aggregate is still no-op")
  void when_update_noop_partial_fields_expect_empty() {
    final Reservation reservation = Reservation.create(ID, HOTEL_ID, ROOM_TYPE_ID, GUEST_ID,
        new ReservationDates(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 15)),
        null, NOW, USER);

    assertThat(reservation.update(ROOM_TYPE_ID, GUEST_ID, reservation.dates(), null,
        NOW.plusSeconds(1), USER)).isEmpty();
    assertThat(reservation.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("delete marks deleted, emits ReservationDeleted once, second time no-op")
  void when_delete_expect_event_once() {
    final Reservation reservation = createReservation();

    final Reservation deleted = reservation.delete(NOW.plusSeconds(1), USER).orElseThrow();

    assertThat(deleted.metadata().isDeleted()).isTrue();
    assertThat(deleted.domainEvents().getFirst().getActionType())
        .isEqualTo("ReservationDeleted");
    assertThat(deleted.delete(NOW.plusSeconds(2), USER)).isEmpty();
  }

  @Test
  @DisplayName("datesChanged reports date differences")
  void when_dates_changed_expect_reported() {
    final Reservation reservation = createReservation();

    assertThat(reservation.datesChanged(reservation.dates())).isFalse();
    assertThat(reservation.datesChanged(
        new ReservationDates(LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 15)))).isTrue();
  }

  @Test
  @DisplayName("ReservationDates: start after end invalid; equal bounds valid")
  void when_invalid_dates_expect_error() {
    assertThatThrownBy(() -> new ReservationDates(LocalDate.of(2026, 1, 16),
        LocalDate.of(2026, 1, 10))).isInstanceOf(DomainError.class)
            .hasMessageContaining("start can not be after end");
    assertThatThrownBy(() -> new ReservationDates(null, LocalDate.of(2026, 1, 10)))
        .isInstanceOf(DomainError.class);
    assertThatThrownBy(() -> new ReservationDates(LocalDate.of(2026, 1, 10), null))
        .isInstanceOf(DomainError.class);
    assertThatThrownBy(() -> new ReservationDates(LocalDate.of(2026, 1, 11),
        LocalDate.of(2026, 1, 10))).isInstanceOf(Exception.class);
    assertThat(
        new ReservationDates(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 10)).start())
        .isEqualTo(LocalDate.of(2026, 1, 10));
  }

  @Test
  @DisplayName("ReservationStatus max 20 chars")
  void when_invalid_status_expect_error() {
    assertThatThrownBy(() -> new ReservationStatus("x".repeat(21))).isInstanceOf(Exception.class);
    assertThat(new ReservationStatus("x".repeat(20)).value()).hasSize(20);
  }
}
