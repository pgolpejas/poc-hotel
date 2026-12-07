package com.hotel.domain.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Optional;

import com.hotel.core.domain.ddd.AggregateRoot;
import com.hotel.core.domain.ddd.DomainValidator;
import com.hotel.core.domain.ddd.Metadata;
import com.hotel.domain.error.InvalidHotelError;
import com.hotel.domain.event.HotelDomainEvent;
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

  /** Creates a brand new Hotel emitting {@link HotelDomainEvent.HotelCreatedEvent}. */
  public static Hotel create(final HotelId id, final HotelName name, final Address address,
      final Instant now, final String user) {
    final Hotel hotel = new Hotel(id, HotelVersion.initial(), name, address, Metadata.create(now, user));
    hotel.registerEvent(HotelDomainEvent.HotelCreatedEvent.builder()
        .id(hotel.id().value())
        .name(hotel.name().value())
        .address(hotel.address().street())
        .city(hotel.address().city())
        .state(hotel.address().state())
        .country(hotel.address().country())
        .postalCode(hotel.address().postalCode())
        .build());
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
    updated.registerEvent(HotelDomainEvent.HotelUpdatedEvent.builder()
        .id(updated.id().value())
        .name(updated.name().value())
        .address(updated.address().street())
        .city(updated.address().city())
        .state(updated.address().state())
        .country(updated.address().country())
        .postalCode(updated.address().postalCode())
        .build());
    return Optional.of(updated);
  }

  /** Deletes the hotel (audited state, not a physical event emission). */
  public Optional<Hotel> delete(final Instant now, final String user) {
    if (this.metadata.isDeleted()) {
      return Optional.empty();
    }
    final Hotel deleted = new Hotel(this.id, this.version, this.name, this.address,
        this.metadata.update(now, user).delete(now, user));
    deleted.registerEvent(HotelDomainEvent.HotelDeletedEvent.builder()
        .id(deleted.id().value())
        .build());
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
}
