package com.hotel.domain.model;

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
import com.hotel.domain.error.InvalidHotelError;
import com.hotel.domain.event.HotelState;
import com.hotel.domain.id.hotel.Address;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.hotel.HotelName;
import com.hotel.domain.id.hotel.HotelVersion;

/**
 * Immutable Hotel aggregate following the snapshot pattern:
 * {@code create}/{@code restore} factories and optional transitions emitting a
 * single domain event per real state change (no-op transitions emit nothing).
 */
public final class Hotel extends AggregateRoot<HotelId> implements Serializable {

  private static final String ENTITY_TYPE = "Hotel";

  @Serial
  private static final long serialVersionUID = 7619183896070437504L;

  private final HotelId id;
  private final HotelVersion version;
  private final HotelName name;
  private final Address address;
  private final Metadata metadata;

  private Hotel(final HotelId id, final HotelVersion version, final HotelName name,
      final Address address, final Metadata metadata) {
    DomainValidator.aggregate(InvalidHotelError::new)
        .notNull("id", id)
        .notNull("version", version)
        .notNull("name", name)
        .notNull("address", address)
        .notNull("metadata", metadata)
        .validate();
    this.id = id;
    this.version = version;
    this.name = name;
    this.address = address;
    this.metadata = metadata;
  }

  /** Creates a brand new Hotel emitting an aggregate creation event. */
  public static Hotel create(final HotelId id, final HotelName name, final Address address,
      final Instant now, final String user) {
    final Hotel hotel = new Hotel(id, HotelVersion.initial(), name, address, Metadata.create(now, user));
    hotel.registerEvent(AggregateDomainEvent.created(ENTITY_TYPE, hotel.id().value().toString(),
        now, user, hotel.version().value(), hotel.state()));
    return hotel;
  }

  /** Rebuilds a persisted aggregate without emitting any event. */
  public static Hotel restore(final HotelId id, final HotelVersion version, final HotelName name,
      final Address address, final Metadata metadata) {
    return new Hotel(id, version, name, address, metadata);
  }

  /** Renames the hotel; a no-op rename returns empty and emits no event. */
  public Optional<Hotel> rename(final HotelName newName, final Instant now, final String user) {
    return this.update(newName, this.address, now, user);
  }

  /** Updates the address; same equal value returns empty and emits no event. */
  public Optional<Hotel> updateAddress(final Address newAddress, final Instant now, final String user) {
    return this.update(this.name, newAddress, now, user);
  }

  /** Updates hotel details as one aggregate transition and one version increment. */
  public Optional<Hotel> update(final HotelName newName, final Address newAddress, final Instant now,
      final String user) {
    if (this.name.equals(newName) && this.address.equals(newAddress)) {
      return Optional.empty();
    }
    final Hotel updated = new Hotel(this.id, this.version.next(), newName, newAddress,
        this.metadata.update(now, user));
    updated.registerEvent(AggregateDomainEvent.updated(ENTITY_TYPE, updated.id().value().toString(),
        now, user, updated.version().value(), List.of(
            AggregateFieldChange.of("name", this.name.value(), updated.name.value()),
            AggregateFieldChange.of("address", this.address.street(), updated.address.street()),
            AggregateFieldChange.of("city", this.address.city(), updated.address.city()),
            AggregateFieldChange.of("state", this.address.state(), updated.address.state()),
            AggregateFieldChange.of("country", this.address.country(), updated.address.country()),
            AggregateFieldChange.of("postalCode", this.address.postalCode(), updated.address.postalCode())
        ).stream().filter(change -> !Objects.equals(change.oldValue(), change.newValue())).toList(),
        updated.state()));
    return Optional.of(updated);
  }

  /** Deletes the hotel (audited state, not a physical event emission). */
  public Optional<Hotel> delete(final Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final Hotel deleted = new Hotel(this.id, this.version.next(), this.name, this.address,
        this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(AggregateDomainEvent.deleted(ENTITY_TYPE, deleted.id().value().toString(),
        now, user, deleted.version().value()));
    return Optional.of(deleted);
  }

  @Override
  public HotelId id() {
    return this.id;
  }

  public HotelVersion version() {
    return this.version;
  }

  public HotelName name() {
    return this.name;
  }

  public Address address() {
    return this.address;
  }

  public Metadata metadata() {
    return this.metadata;
  }

  private HotelState state() {
    return new HotelState(this.id.value().toString(), this.name.value(), this.address.street(),
        this.address.city(), this.address.state(), this.address.country(), this.address.postalCode());
  }
}
