package com.hotel.domain.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Map;

import com.hotel.core.domain.ddd.AggregateRoot;
import com.hotel.core.domain.ddd.AggregateDomainEvent;
import com.hotel.core.domain.ddd.AggregateFieldChange;
import com.hotel.core.domain.ddd.DomainValidator;
import com.hotel.core.domain.ddd.Metadata;
import com.hotel.domain.error.InvalidRoomError;
import com.hotel.domain.event.RoomState;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.room.RoomFloor;
import com.hotel.domain.id.room.RoomId;
import com.hotel.domain.id.room.RoomName;
import com.hotel.domain.id.room.RoomNumber;

/**
 * Immutable Room aggregate (snapshot pattern). Carries the invariant of
 * belonging to the parent Hotel through the typed {@link HotelId}.
 *
 * <p>Transitions returning {@link Optional#empty()} are real no-ops and emit
 * no event.</p>
 */
public final class Room extends AggregateRoot<RoomId> implements Serializable {

  @Serial
  private static final long serialVersionUID = -7951604688458631729L;
  private static final String FLOOR_FIELD = "floor";

  public record Details(
      Integer roomTypeId,
      HotelId hotelId,
      RoomName name,
      RoomFloor floor,
      RoomNumber roomNumber,
      boolean available) {

    public Details {
      DomainValidator.aggregate(InvalidRoomError::new)
          .notNull("roomTypeId", roomTypeId)
          .notNull("hotelId", hotelId)
          .notNull(FLOOR_FIELD, floor)
          .notNull("roomNumber", roomNumber)
          .validate();
    }
  }

  private final RoomId id;
  private final int version;
  private final Integer roomTypeId;
  private final HotelId hotelId;
  private final RoomName name;
  private final RoomFloor floor;
  private final RoomNumber roomNumber;
  private final boolean available;
  private final Metadata metadata;

  private Room(final RoomId id, final int version, final Details details, final Metadata metadata) {
    if (details == null) {
      throw new InvalidRoomError(List.of("details can not be null"));
    }
    DomainValidator.aggregate(InvalidRoomError::new)
        .notNull("id", id)
        .nonNegative("version", version)
        .notNull("metadata", metadata)
        .notNull(FLOOR_FIELD, details.floor())
        .validate();
    this.id = id;
    this.version = version;
    this.roomTypeId = details.roomTypeId();
    this.hotelId = details.hotelId();
    this.name = details.name();
    this.floor = details.floor();
    this.roomNumber = details.roomNumber();
    this.available = details.available();
    this.metadata = metadata;
  }

  /** Creates a brand new Room emitting an aggregate creation event. */
  public static Room create(final RoomId id, final Details details, final Instant now, final String user) {
    final Room room = new Room(id, 0, details, Metadata.create(now, user));
    room.registerEvent(AggregateDomainEvent.created("Room", room.id().value().toString(),
        now, user, room.version(), room.state()));
    return room;
  }

  /** Rebuilds a persisted Room without emitting events. */
  public static Room restore(
      final RoomId id, final int version, final Details details, final Metadata metadata) {
    return new Room(id, version, details, metadata);
  }

  /** Replaces the room data; a no-op returns empty and emits no event. */
  public Optional<Room> update(final RoomName newName, final RoomFloor newFloor,
      final RoomNumber newRoomNumber, final Instant now, final String user) {
    return this.update(newName, newFloor, newRoomNumber, this.available, now, user);
  }

  /** Replaces room data and availability as one transition and one event. */
  public Optional<Room> update(final RoomName newName, final RoomFloor newFloor,
      final RoomNumber newRoomNumber, final boolean newAvailable, final Instant now, final String user) {
    if (newFloor == null) {
      throw new InvalidRoomError(List.of("floor can not be null"));
    }
    if (Objects.equals(this.name, newName) && Objects.equals(this.floor, newFloor)
        && Objects.equals(this.roomNumber, newRoomNumber) && this.available == newAvailable) {
      return Optional.empty();
    }
    final boolean onlyFloorChanged = !Objects.equals(this.floor, newFloor)
        && Objects.equals(this.name, newName)
        && Objects.equals(this.roomNumber, newRoomNumber)
        && this.available == newAvailable;
    DomainValidator.aggregate(InvalidRoomError::new)
        .isTrue("Only the floor can not be updated alone without other data",
            !onlyFloorChanged)
        .validate();
    final Room updated = new Room(this.id, this.version + 1,
        new Details(this.roomTypeId, this.hotelId, newName, newFloor, newRoomNumber, newAvailable),
        this.metadata.update(now, user));
    updated.registerEvent(AggregateDomainEvent.updated("Room", updated.id().value().toString(),
        now, user, updated.version(), List.of(
            AggregateFieldChange.of("name", value(this.name), value(updated.name)),
            AggregateFieldChange.of(FLOOR_FIELD, value(this.floor), value(updated.floor)),
            AggregateFieldChange.of("roomNumber", this.roomNumber.value(), updated.roomNumber.value()),
            AggregateFieldChange.of("available", this.available, updated.available)
        ).stream().filter(change -> !Objects.equals(change.oldValue(), change.newValue())).toList(),
        updated.state()));
    return Optional.of(updated);
  }

  /** Marks the room as unavailable; no-op if already unavailable. */
  public Optional<Room> markUnavailable(final Instant now, final String user) {
    return setAvailability(false, now, user);
  }

  /** Marks the room as available; no-op if already available. */
  public Optional<Room> markAvailable(final Instant now, final String user) {
    return setAvailability(true, now, user);
  }

  private Optional<Room> setAvailability(final boolean newAvailable, final Instant now,
      final String user) {
    if (this.available == newAvailable) {
      return Optional.empty();
    }
    final Room updated = new Room(this.id, this.version + 1,
        new Details(this.roomTypeId, this.hotelId, this.name, this.floor, this.roomNumber, newAvailable),
        this.metadata.update(now, user));
    updated.registerEvent(AggregateDomainEvent.updated("Room", updated.id().value().toString(),
        now, user, updated.version(),
        List.of(AggregateFieldChange.of("available", this.available, updated.available)),
        updated.state()));
    return Optional.of(updated);
  }

  /** Deletes the room (audited state, single aggregate deletion event). */
  public Optional<Room> delete(final Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final Room deleted = new Room(this.id, this.version + 1,
        new Details(this.roomTypeId, this.hotelId, this.name, this.floor, this.roomNumber, this.available),
        this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(AggregateDomainEvent.deleted("Room", deleted.id().value().toString(),
        now, user, deleted.version(), Map.of("hotelId", this.hotelId.value().toString())));
    return Optional.of(deleted);
  }

  @Override
  public RoomId id() {
    return this.id;
  }

  public int version() {
    return this.version;
  }

  public Integer roomTypeId() {
    return this.roomTypeId;
  }

  public HotelId hotelId() {
    return this.hotelId;
  }

  public RoomName name() {
    return this.name;
  }

  public RoomFloor floor() {
    return this.floor;
  }

  public RoomNumber roomNumber() {
    return this.roomNumber;
  }

  public boolean available() {
    return this.available;
  }

  public Metadata metadata() {
    return this.metadata;
  }

  private RoomState state() {
    return new RoomState(this.id.value().toString(), this.roomTypeId, this.hotelId.value().toString(),
        value(this.name), value(this.floor), this.roomNumber.value(), this.available);
  }

  private static String value(final RoomName name) {
    return name == null ? null : name.value();
  }

  private static Integer value(final RoomFloor floor) {
    if (floor == null) {
      throw new InvalidRoomError(List.of(FLOOR_FIELD + " can not be null"));
    }
    return floor.value();
  }
}
