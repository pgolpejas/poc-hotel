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
import com.reservation.domain.error.InvalidRoomTypeInventoryError;
import com.reservation.domain.event.RoomTypeInventoryState;
import com.reservation.domain.id.inventory.InventoryDate;
import com.reservation.domain.id.inventory.InventoryUnits;
import com.reservation.domain.id.inventory.RoomTypeInventoryId;
import com.reservation.domain.id.reservation.HotelRefId;

/**
 * Immutable RoomTypeInventory aggregate (snapshot pattern). Transitions
 * returning {@link Optional#empty()} are no-ops and emit no event.
 */
public final class RoomTypeInventory extends AggregateRoot<RoomTypeInventoryId> implements Serializable {

  private static final String ENTITY_TYPE = "RoomTypeInventory";

  @Serial
  private static final long serialVersionUID = 7619183896070437504L;

  public record Details(
      HotelRefId hotelId,
      Integer roomTypeId,
      InventoryDate date,
      InventoryUnits totalInventory,
      InventoryUnits totalReserved) {

    public Details {
      DomainValidator.aggregate(InvalidRoomTypeInventoryError::new)
          .notNull("hotelId", hotelId)
          .notNull("roomTypeId", roomTypeId)
          .notNull("date", date)
          .notNull("totalInventory", totalInventory)
          .notNull("totalReserved", totalReserved)
          .validate();
    }
  }

  private final RoomTypeInventoryId id;
  private final int version;
  private final HotelRefId hotelId;
  private final Integer roomTypeId;
  private final InventoryDate date;
  private final InventoryUnits totalInventory;
  private final InventoryUnits totalReserved;
  private final Metadata metadata;

  private RoomTypeInventory(
      final RoomTypeInventoryId id, final int version, final Details details, final Metadata metadata) {
    if (details == null) {
      throw new InvalidRoomTypeInventoryError(List.of("details can not be null"));
    }
    DomainValidator.aggregate(InvalidRoomTypeInventoryError::new)
        .notNull("id", id)
        .nonNegative("version", version)
        .notNull("metadata", metadata)
        .validate();
    this.id = id;
    this.version = version;
    this.hotelId = details.hotelId();
    this.roomTypeId = details.roomTypeId();
    this.date = details.date();
    this.totalInventory = details.totalInventory();
    this.totalReserved = details.totalReserved();
    this.metadata = metadata;
  }

  /** Creates inventory emitting an aggregate creation event. */
  public static RoomTypeInventory create(
      final RoomTypeInventoryId id, final Details details, final Instant now, final String user) {
    final RoomTypeInventory inventory = new RoomTypeInventory(id, 0, details, Metadata.create(now, user));
    inventory.registerEvent(AggregateDomainEvent.created(ENTITY_TYPE,
        inventory.id().value().toString(), now, user, inventory.version(), inventory.state()));
    return inventory;
  }

  /** Rebuilds a persisted inventory without emitting events. */
  public static RoomTypeInventory restore(
      final RoomTypeInventoryId id, final int version, final Details details, final Metadata metadata) {
    return new RoomTypeInventory(id, version, details, metadata);
  }

  /** Replaces units; a no-op returns empty and emits no event. */
  public Optional<RoomTypeInventory> update(final InventoryUnits newTotalInventory,
      final InventoryUnits newTotalReserved, final Instant now, final String user) {
    if (this.totalInventory.equals(newTotalInventory) && this.totalReserved.equals(newTotalReserved)) {
      return Optional.empty();
    }
    final RoomTypeInventory updated = new RoomTypeInventory(this.id, this.version + 1,
        new Details(this.hotelId, this.roomTypeId, this.date, newTotalInventory, newTotalReserved),
        this.metadata.update(now, user));
    updated.registerEvent(AggregateDomainEvent.updated(ENTITY_TYPE,
        updated.id().value().toString(), now, user, updated.version(), List.of(
            AggregateFieldChange.of("totalInventory", this.totalInventory.value(), updated.totalInventory.value()),
            AggregateFieldChange.of("totalReserved", this.totalReserved.value(), updated.totalReserved.value())
        ).stream().filter(change -> !Objects.equals(change.oldValue(), change.newValue())).toList(),
        updated.state()));
    return Optional.of(updated);
  }

  /** Convenience transition used by reservation flows. */
  public Optional<RoomTypeInventory> reserveOne(final Instant now, final String user) {
    return update(new InventoryUnits(this.totalInventory.value() - 1),
        new InventoryUnits(this.totalReserved.value() + 1), now, user);
  }

  /** Convenience transition used when cancelling reservations. */
  public Optional<RoomTypeInventory> releaseOne(final Instant now, final String user) {
    return update(new InventoryUnits(this.totalInventory.value() + 1),
        new InventoryUnits(this.totalReserved.value() - 1), now, user);
  }

  /** Deletes the inventory (audited state). */
  public Optional<RoomTypeInventory> delete(final Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final RoomTypeInventory deleted = new RoomTypeInventory(this.id, this.version + 1,
        new Details(this.hotelId, this.roomTypeId, this.date, this.totalInventory, this.totalReserved),
        this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(AggregateDomainEvent.deleted(ENTITY_TYPE,
        deleted.id().value().toString(), now, user, deleted.version()));
    return Optional.of(deleted);
  }

  public long totalInventory() {
    return this.totalInventory.value();
  }

  public long totalReserved() {
    return this.totalReserved.value();
  }

  @Override
  public RoomTypeInventoryId id() {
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

  public InventoryDate date() {
    return this.date;
  }

  public Metadata metadata() {
    return this.metadata;
  }

  private RoomTypeInventoryState state() {
    return new RoomTypeInventoryState(this.id.value().toString(), this.hotelId.value().toString(),
        this.roomTypeId, this.date.value().toString(), this.totalInventory.value(), this.totalReserved.value());
  }
}
