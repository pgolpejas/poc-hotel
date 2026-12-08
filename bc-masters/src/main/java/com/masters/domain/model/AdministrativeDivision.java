package com.masters.domain.model;

import com.masters.domain.event.FieldChange;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.event.MasterDataState.AdministrativeDivisionState;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class AdministrativeDivision extends AggregateRoot<AdministrativeDivisionId> {

  private static final String ENTITY_TYPE = "AdministrativeDivision";

  private final AdministrativeDivisionId id;
  private final CountryId countryId;
  private final String code;
  private final String name;
  private final int divisionLevel;
  private final boolean active;
  private final int version;

  private AdministrativeDivision(final AdministrativeDivisionId id, final CountryId countryId,
      final String code, final String name, final int divisionLevel, final boolean active,
      final int version) {
    this.id = Objects.requireNonNull(id);
    this.countryId = Objects.requireNonNull(countryId);
    this.code = MasterDataValidation.requiredText(code, "code", 32);
    this.name = MasterDataValidation.requiredText(name, "name", 150);
    this.divisionLevel = MasterDataValidation.positive(divisionLevel, "divisionLevel");
    this.active = active;
    this.version = MasterDataValidation.nonNegative(version, "version");
  }

  public static AdministrativeDivision create(final AdministrativeDivisionId id, final CountryId countryId,
      final String code, final String name, final int divisionLevel, final boolean active,
      final MasterDataEventContext eventContext) {
    final AdministrativeDivision division = new AdministrativeDivision(id, countryId, code, name,
        divisionLevel, active, 0);
    division.registerEvent(MasterDataDomainEvent.created(ENTITY_TYPE, id.value().toString(),
        eventContext.occurredOn(), eventContext.triggeredBy(), division.version, division.state()));
    return division;
  }

  public static AdministrativeDivision restore(final AdministrativeDivisionId id, final CountryId countryId,
      final String code, final String name, final int divisionLevel, final boolean active, final int version) {
    return new AdministrativeDivision(id, countryId, code, name, divisionLevel, active, version);
  }

  public Optional<AdministrativeDivision> update(final String newCode, final String newName,
      final int newDivisionLevel, final boolean newActive, final Instant now, final String triggeredBy) {
    final AdministrativeDivision updated = new AdministrativeDivision(this.id, this.countryId,
        newCode, newName, newDivisionLevel, newActive, this.version + 1);
    final List<FieldChange> changes = new ArrayList<>();
    if (!Objects.equals(this.code, updated.code)) {
      changes.add(FieldChange.of("code", this.code, updated.code));
    }
    if (!Objects.equals(this.name, updated.name)) {
      changes.add(FieldChange.of("name", this.name, updated.name));
    }
    if (this.divisionLevel != updated.divisionLevel) {
      changes.add(FieldChange.of("divisionLevel", this.divisionLevel, updated.divisionLevel));
    }
    if (this.active != updated.active) {
      changes.add(FieldChange.of("active", this.active, updated.active));
    }
    if (changes.isEmpty()) {
      return Optional.empty();
    }
    updated.registerEvent(MasterDataDomainEvent.updated(ENTITY_TYPE,
        this.id.value().toString(), now, triggeredBy, updated.version, changes, updated.state()));
    return Optional.of(updated);
  }

  public AdministrativeDivision delete(final Instant now, final String triggeredBy) {
    final AdministrativeDivision deleted = new AdministrativeDivision(this.id, this.countryId,
        this.code, this.name, this.divisionLevel, this.active, this.version + 1);
    deleted.registerEvent(MasterDataDomainEvent.deleted(ENTITY_TYPE,
        this.id.value().toString(), now, triggeredBy, deleted.version));
    return deleted;
  }

  private AdministrativeDivisionState state() {
    return new AdministrativeDivisionState(this.id.value(), this.countryId.value(), this.code,
        this.name, this.divisionLevel, this.active);
  }

  @Override
  public AdministrativeDivisionId id() {
    return this.id;
  }

  public CountryId countryId() {
    return this.countryId;
  }

  public String code() {
    return this.code;
  }

  public String name() {
    return this.name;
  }

  public int divisionLevel() {
    return this.divisionLevel;
  }

  public boolean active() {
    return this.active;
  }

  public int version() {
    return this.version;
  }
}
