package com.reservation.domain.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.hotel.core.domain.ddd.AggregateRoot;
import com.hotel.core.domain.ddd.AggregateDomainEvent;
import com.hotel.core.domain.ddd.AggregateFieldChange;
import com.hotel.core.domain.ddd.DomainValidator;
import com.hotel.core.domain.ddd.Metadata;
import com.reservation.domain.error.InvalidReservationError;
import com.reservation.domain.event.ReservationState;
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

  private static final String ENTITY_TYPE = "Reservation";

  @Serial
  private static final long serialVersionUID = 7619183896070437504L;

  public record Details(
      HotelRefId hotelId,
      Integer roomTypeId,
      GuestId guestId,
      ReservationDates dates,
      ReservationStatus status) {

    public Details {
      DomainValidator.aggregate(InvalidReservationError::new)
          .notNull("hotelId", hotelId)
          .notNull("roomTypeId", roomTypeId)
          .notNull("guestId", guestId)
          .notNull("dates", dates)
          .validate();
    }
  }

  private final ReservationId id;
  private final int version;
  private final HotelRefId hotelId;
  private final Integer roomTypeId;
  private final GuestId guestId;
  private final ReservationDates dates;
  private final ReservationStatus status;
  private final Metadata metadata;

  private Reservation(final ReservationId id, final int version, final Details details, final Metadata metadata) {
    if (details == null) {
      throw new InvalidReservationError(List.of("details can not be null"));
    }
    DomainValidator.aggregate(InvalidReservationError::new)
        .notNull("id", id)
        .nonNegative("version", version)
        .notNull("metadata", metadata)
        .validate();
    this.id = id;
    this.version = version;
    this.hotelId = details.hotelId();
    this.roomTypeId = details.roomTypeId();
    this.guestId = details.guestId();
    this.dates = details.dates();
    this.status = details.status();
    this.metadata = metadata;
  }

  /** Creates a reservation emitting an aggregate creation event. */
  public static Reservation create(
      final ReservationId id, final Details details, final Instant now, final String user) {
    final Reservation reservation = new Reservation(id, 0, details, Metadata.create(now, user));
    reservation.registerEvent(AggregateDomainEvent.created(ENTITY_TYPE, reservation.id().value().toString(),
        now, user, reservation.version(), reservation.state()));
    return reservation;
  }

  /** Rebuilds a persisted reservation without emitting events. */
  public static Reservation restore(
      final ReservationId id, final int version, final Details details, final Metadata metadata) {
    return new Reservation(id, version, details, metadata);
  }

  /** Replaces the reservation data; a no-op returns empty and emits no event. */
  public Optional<Reservation> update(final Integer newRoomTypeId, final GuestId newGuestId,
      final ReservationDates newDates, final ReservationStatus newStatus, final Instant now,
      final String user) {
    if (Objects.equals(this.roomTypeId, newRoomTypeId) && Objects.equals(this.guestId, newGuestId)
        && Objects.equals(this.dates, newDates) && Objects.equals(this.status, newStatus)) {
      return Optional.empty();
    }
    final Reservation updated = new Reservation(this.id, this.version + 1,
        new Details(this.hotelId, newRoomTypeId, newGuestId, newDates, newStatus),
        this.metadata.update(now, user));
    updated.registerEvent(AggregateDomainEvent.updated(ENTITY_TYPE, updated.id().value().toString(),
        now, user, updated.version(), List.of(
            AggregateFieldChange.of("roomTypeId", this.roomTypeId, updated.roomTypeId),
            AggregateFieldChange.of("guestId", this.guestId.value(), updated.guestId.value()),
            AggregateFieldChange.of("start", this.dates.start(), updated.dates.start()),
            AggregateFieldChange.of("end", this.dates.end(), updated.dates.end()),
            AggregateFieldChange.of("status", value(this.status), value(updated.status))
        ).stream().filter(change -> !Objects.equals(change.oldValue(), change.newValue())).toList(),
        updated.state()));
    return Optional.of(updated);
  }

  /** Deletes the reservation (audited state, single Deleted event). */
  public Optional<Reservation> delete(final Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final Reservation deleted = new Reservation(this.id, this.version + 1,
        new Details(this.hotelId, this.roomTypeId, this.guestId, this.dates, this.status),
        this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(AggregateDomainEvent.deleted(ENTITY_TYPE, deleted.id().value().toString(),
        now, user, deleted.version()));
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

  private ReservationState state() {
    return new ReservationState(this.id.value().toString(), this.hotelId.value().toString(),
        this.roomTypeId, this.guestId.value().toString(), this.dates.start().toString(),
        this.dates.end().toString(), value(this.status));
  }

  private static String value(final ReservationStatus status) {
    return status == null ? null : status.value();
  }
}
