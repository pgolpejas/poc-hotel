package com.reservation.domain.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import com.hotel.core.domain.ddd.AggregateRoot;
import com.hotel.core.domain.ddd.DomainValidator;
import com.hotel.core.domain.ddd.Metadata;
import com.reservation.domain.error.InvalidReservationError;
import com.reservation.domain.event.ReservationDomainEvent;
import com.reservation.domain.id.reservation.GuestId;
import com.reservation.domain.id.reservation.HotelRefId;
import com.reservation.domain.id.reservation.ReservationDates;
import com.reservation.domain.id.reservation.ReservationId;
import com.reservation.domain.id.reservation.ReservationStatus;

/**
 * Immutable Reservation aggregate (snapshot pattern). Transitions returning
 * {@link Optional#empty()} are no-ops and emit no event.
 */
public final class Reservation extends AggregateRoot<ReservationId> implements Serializable {

  @Serial
  private static final long serialVersionUID = 7619183896070437504L;

  private final ReservationId id;
  private final int version;
  private final HotelRefId hotelId;
  private final Integer roomTypeId;
  private final GuestId guestId;
  private final ReservationDates dates;
  private final ReservationStatus status;
  private final Metadata metadata;

  private Reservation(final ReservationId id, final int version, final HotelRefId hotelId,
      final Integer roomTypeId, final GuestId guestId, final ReservationDates dates,
      final ReservationStatus status, final Metadata metadata) {
    DomainValidator.aggregate(InvalidReservationError::new)
        .notNull("id", id)
        .nonNegative("version", version)
        .notNull("hotelId", hotelId)
        .notNull("roomTypeId", roomTypeId)
        .notNull("guestId", guestId)
        .notNull("dates", dates)
        .notNull("metadata", metadata)
        .validate();
    this.id = id;
    this.version = version;
    this.hotelId = hotelId;
    this.roomTypeId = roomTypeId;
    this.guestId = guestId;
    this.dates = dates;
    this.status = status;
    this.metadata = metadata;
  }

  /** Creates a reservation emitting {@link ReservationDomainEvent.ReservationCreatedEvent}. */
  public static Reservation create(final ReservationId id, final HotelRefId hotelId,
      final Integer roomTypeId, final GuestId guestId, final ReservationDates dates,
      final ReservationStatus status, final Instant now, final String user) {
    final Reservation reservation = new Reservation(id, 0, hotelId, roomTypeId, guestId, dates,
        status, Metadata.create(now, user));
    reservation.registerEvent(ReservationDomainEvent.ReservationCreatedEvent.builder()
        .id(reservation.id().value())
        .hotelId(reservation.hotelId().value())
        .roomTypeId(reservation.roomTypeId())
        .guestId(reservation.guest().value())
        .start(reservation.dates().start())
        .end(reservation.dates().end())
        .status(reservation.status() == null ? null : reservation.status().value())
        .build());
    return reservation;
  }

  /** Rebuilds a persisted reservation without emitting events. */
  public static Reservation restore(final ReservationId id, final int version,
      final HotelRefId hotelId, final Integer roomTypeId, final GuestId guestId,
      final ReservationDates dates, final ReservationStatus status, final Metadata metadata) {
    return new Reservation(id, version, hotelId, roomTypeId, guestId, dates, status, metadata);
  }

  /** Replaces the reservation data; a no-op returns empty and emits no event. */
  public Optional<Reservation> update(final Integer newRoomTypeId, final GuestId newGuestId,
      final ReservationDates newDates, final ReservationStatus newStatus, final Instant now,
      final String user) {
    if (Objects.equals(this.roomTypeId, newRoomTypeId) && Objects.equals(this.guestId, newGuestId)
        && Objects.equals(this.dates, newDates) && Objects.equals(this.status, newStatus)) {
      return Optional.empty();
    }
    final Reservation updated = new Reservation(this.id, this.version + 1, this.hotelId,
        newRoomTypeId, newGuestId, newDates, newStatus, this.metadata.update(now, user));
    updated.registerEvent(ReservationDomainEvent.ReservationUpdatedEvent.builder()
        .id(updated.id().value())
        .hotelId(updated.hotelId().value())
        .roomTypeId(updated.roomTypeId())
        .guestId(updated.guest().value())
        .start(updated.dates().start())
        .end(updated.dates().end())
        .status(updated.status() == null ? null : updated.status().value())
        .build());
    return Optional.of(updated);
  }

  /** Deletes the reservation (audited state, single Deleted event). */
  public Optional<Reservation> delete(final Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final Reservation deleted = new Reservation(this.id, this.version, this.hotelId,
        this.roomTypeId, this.guestId, this.dates, this.status, this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(ReservationDomainEvent.ReservationDeletedEvent.builder()
        .id(deleted.id().value())
        .build());
    return Optional.of(deleted);
  }

  public boolean datesChanged(final ReservationDates other) {
    return !this.dates.equals(other);
  }

  @Override
  public ReservationId id() {
    return this.id;
  }

  public int version() {
    return this.version;
  }

  public HotelRefId hotelId() {
    return this.hotelId;
  }

  public Integer roomTypeId() {
    return this.roomTypeId;
  }

  public GuestId guest() {
    return this.guestId;
  }

  public ReservationDates dates() {
    return this.dates;
  }

  public ReservationStatus status() {
    return this.status;
  }

  public Metadata metadata() {
    return this.metadata;
  }
}
