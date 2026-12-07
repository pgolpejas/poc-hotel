package com.hotel.domain.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import com.hotel.core.domain.ddd.AggregateRoot;
import com.hotel.core.domain.ddd.DomainValidator;
import com.hotel.core.domain.ddd.Metadata;
import com.hotel.domain.error.InvalidRoomError;
import com.hotel.domain.event.RoomDomainEvent;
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

  private final RoomId id;
  private final int version;
  private final Integer roomTypeId;
  private final HotelId hotelId;
  private final RoomName name;
  private final RoomFloor floor;
  private final RoomNumber roomNumber;
  private final boolean available;
  private final Metadata metadata;

  private Room(final RoomId id, final int version, final Integer roomTypeId, final HotelId hotelId,
      final RoomName name, final RoomFloor floor, final RoomNumber roomNumber,
      final boolean available, final Metadata metadata) {
    DomainValidator.aggregate(InvalidRoomError::new)
        .notNull("id", id)
        .nonNegative("version", version)
        .notNull("roomTypeId", roomTypeId)
        .notNull("hotelId", hotelId)
        .notNull("floor", floor)
        .notNull("roomNumber", roomNumber)
        .notNull("metadata", metadata)
        .validate();
    this.id = id;
    this.version = version;
    this.roomTypeId = roomTypeId;
    this.hotelId = hotelId;
    this.name = name;
    this.floor = floor;
    this.roomNumber = roomNumber;
    this.available = available;
    this.metadata = metadata;
  }

  /** Creates a brand new Room emitting {@link RoomDomainEvent.RoomCreatedEvent}. */
  public static Room create(final RoomId id, final Integer roomTypeId, final HotelId hotelId,
      final RoomName name, final RoomFloor floor, final RoomNumber roomNumber,
      final boolean available, final java.time.Instant now, final String user) {
    final Room room = new Room(id, 0, roomTypeId, hotelId, name, floor, roomNumber, available,
        Metadata.create(now, user));
    room.registerEvent(RoomDomainEvent.RoomCreatedEvent.builder()
        .id(room.id().value())
        .roomTypeId(room.roomTypeId())
        .hotelId(room.hotelId().value())
        .name(room.name() == null ? null : room.name().value())
        .floor(room.floor().value())
        .roomNumber(room.roomNumber().value())
        .available(room.available())
        .build());
    return room;
  }

  /** Rebuilds a persisted Room without emitting events. */
  public static Room restore(final RoomId id, final int version, final Integer roomTypeId,
      final HotelId hotelId, final RoomName name, final RoomFloor floor,
      final RoomNumber roomNumber, final boolean available, final Metadata metadata) {
    return new Room(id, version, roomTypeId, hotelId, name, floor, roomNumber, available, metadata);
  }

  /** Replaces the room data; a no-op returns empty and emits no event. */
  public Optional<Room> update(final RoomName newName, final RoomFloor newFloor,
      final RoomNumber newRoomNumber, final java.time.Instant now, final String user) {
    if (Objects.equals(this.name, newName) && Objects.equals(this.floor, newFloor)
        && Objects.equals(this.roomNumber, newRoomNumber)) {
      return Optional.empty();
    }
    DomainValidator.aggregate(InvalidRoomError::new)
        .isTrue("Only the floor can not be updated alone without other data",
            !Objects.equals(this.name, newName) || !Objects.equals(this.roomNumber, newRoomNumber))
        .validate();
    final Room updated = new Room(this.id, this.version + 1, this.roomTypeId, this.hotelId, newName,
        newFloor, newRoomNumber, this.available, this.metadata.update(now, user));
    updated.registerEvent(RoomDomainEvent.RoomUpdatedEvent.builder()
        .id(updated.id().value())
        .roomTypeId(updated.roomTypeId())
        .hotelId(updated.hotelId().value())
        .name(updated.name() == null ? null : updated.name().value())
        .floor(updated.floor().value())
        .roomNumber(updated.roomNumber().value())
        .available(updated.available())
        .build());
    return Optional.of(updated);
  }

  /** Marks the room as unavailable; no-op if already unavailable. */
  public Optional<Room> markUnavailable(final java.time.Instant now, final String user) {
    return setAvailability(false, now, user);
  }

  /** Marks the room as available; no-op if already available. */
  public Optional<Room> markAvailable(final java.time.Instant now, final String user) {
    return setAvailability(true, now, user);
  }

  private Optional<Room> setAvailability(final boolean newAvailable, final java.time.Instant now,
      final String user) {
    if (this.available == newAvailable) {
      return Optional.empty();
    }
    final Room updated = new Room(this.id, this.version + 1, this.roomTypeId, this.hotelId,
        this.name, this.floor, this.roomNumber, newAvailable, this.metadata.update(now, user));
    updated.registerEvent(RoomDomainEvent.RoomUpdatedEvent.builder()
        .id(updated.id().value())
        .roomTypeId(updated.roomTypeId())
        .hotelId(updated.hotelId().value())
        .name(updated.name() == null ? null : updated.name().value())
        .floor(updated.floor().value())
        .roomNumber(updated.roomNumber().value())
        .available(updated.available())
        .build());
    return Optional.of(updated);
  }

  /** Deletes the room (audited state, single {@link RoomDomainEvent.RoomDeletedEvent}). */
  public Optional<Room> delete(final java.time.Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final Room deleted = new Room(this.id, this.version, this.roomTypeId, this.hotelId, this.name,
        this.floor, this.roomNumber, this.available, this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(RoomDomainEvent.RoomDeletedEvent.builder()
        .id(deleted.id().value())
        .build());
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
}
