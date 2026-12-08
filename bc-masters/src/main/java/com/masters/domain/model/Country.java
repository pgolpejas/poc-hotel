package com.masters.domain.model;

import com.masters.domain.event.FieldChange;
import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.event.MasterDataState.CountryState;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class Country extends AggregateRoot<CountryId> {

  private static final String ENTITY_TYPE = "Country";

  private final CountryId id;
  private final String isoAlpha3;
  private final String name;
  private final boolean active;
  private final int version;

  private Country(final CountryId id, final String isoAlpha3, final String name,
      final boolean active, final int version) {
    this.id = Objects.requireNonNull(id);
    if (isoAlpha3 == null || !isoAlpha3.matches("[A-Z]{3}")) {
      throw new com.masters.domain.error.InvalidMasterDataException(
          "Country ISO alpha-3 code must contain three uppercase letters");
    }
    this.isoAlpha3 = isoAlpha3;
    this.name = MasterDataValidation.requiredText(name, "name", 150);
    this.active = active;
    this.version = MasterDataValidation.nonNegative(version, "version");
  }

  public static Country create(final CountryId id, final String isoAlpha3, final String name,
      final boolean active, final Instant now, final String triggeredBy) {
    final Country country = new Country(id, isoAlpha3, name, active, 0);
    country.registerEvent(MasterDataDomainEvent.created(ENTITY_TYPE, id.value(), now, triggeredBy,
        country.version, country.state()));
    return country;
  }

  public static Country restore(final CountryId id, final String isoAlpha3, final String name,
      final boolean active, final int version) {
    return new Country(id, isoAlpha3, name, active, version);
  }

  public Optional<Country> update(final String newIsoAlpha3, final String newName,
      final boolean newActive, final Instant now, final String triggeredBy) {
    final Country updated = new Country(this.id, newIsoAlpha3, newName, newActive, this.version + 1);
    final List<FieldChange> changes = new ArrayList<>();
    if (!Objects.equals(this.isoAlpha3, updated.isoAlpha3)) {
      changes.add(FieldChange.of("isoAlpha3", this.isoAlpha3, updated.isoAlpha3));
    }
    if (!Objects.equals(this.name, updated.name)) {
      changes.add(FieldChange.of("name", this.name, updated.name));
    }
    if (this.active != updated.active) {
      changes.add(FieldChange.of("active", this.active, updated.active));
    }
    if (changes.isEmpty()) {
      return Optional.empty();
    }
    updated.registerEvent(MasterDataDomainEvent.updated(ENTITY_TYPE, this.id.value(), now, triggeredBy,
        updated.version, changes, updated.state()));
    return Optional.of(updated);
  }

  public Country delete(final Instant now, final String triggeredBy) {
    final Country deleted = new Country(this.id, this.isoAlpha3, this.name, this.active, this.version + 1);
    deleted.registerEvent(MasterDataDomainEvent.deleted(ENTITY_TYPE, this.id.value(), now, triggeredBy,
        deleted.version));
    return deleted;
  }

  private CountryState state() {
    return new CountryState(this.id.value(), this.isoAlpha3, this.name, this.active);
  }

  @Override
  public CountryId id() {
    return this.id;
  }

  public String isoAlpha3() {
    return this.isoAlpha3;
  }

  public String name() {
    return this.name;
  }

  public boolean active() {
    return this.active;
  }

  public int version() {
    return this.version;
  }
}
