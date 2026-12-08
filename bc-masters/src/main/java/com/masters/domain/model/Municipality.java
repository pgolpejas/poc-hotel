package com.masters.domain.model;

import com.masters.domain.event.FieldChange;
import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.event.MasterDataState.MunicipalityState;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class Municipality extends AggregateRoot<MunicipalityId> {

  private static final String ENTITY_TYPE = "Municipality";

  private final MunicipalityId id;
  private final AdministrativeDivisionId administrativeDivisionId;
  private final String code;
  private final String name;
  private final boolean active;
  private final int version;

  private Municipality(final MunicipalityId id, final AdministrativeDivisionId administrativeDivisionId,
      final String code, final String name, final boolean active, final int version) {
    this.id = Objects.requireNonNull(id);
    this.administrativeDivisionId = Objects.requireNonNull(administrativeDivisionId);
    this.code = MasterDataValidation.requiredText(code, "code", 32);
    this.name = MasterDataValidation.requiredText(name, "name", 150);
    this.active = active;
    this.version = MasterDataValidation.nonNegative(version, "version");
  }

  public static Municipality create(final MunicipalityId id,
      final AdministrativeDivisionId administrativeDivisionId, final String code, final String name,
      final boolean active, final Instant now, final String triggeredBy) {
    final Municipality municipality = new Municipality(id, administrativeDivisionId, code, name, active, 0);
    municipality.registerEvent(MasterDataDomainEvent.created(ENTITY_TYPE, id.value().toString(),
        now, triggeredBy, municipality.version, municipality.state()));
    return municipality;
  }

  public static Municipality restore(final MunicipalityId id,
      final AdministrativeDivisionId administrativeDivisionId, final String code, final String name,
      final boolean active, final int version) {
    return new Municipality(id, administrativeDivisionId, code, name, active, version);
  }

  public Optional<Municipality> update(final String newCode, final String newName,
      final boolean newActive, final Instant now, final String triggeredBy) {
    final Municipality updated = new Municipality(this.id, this.administrativeDivisionId,
        newCode, newName, newActive, this.version + 1);
    final List<FieldChange> changes = new ArrayList<>();
    if (!Objects.equals(this.code, updated.code)) {
      changes.add(FieldChange.of("code", this.code, updated.code));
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
    updated.registerEvent(MasterDataDomainEvent.updated(ENTITY_TYPE, this.id.value().toString(),
        now, triggeredBy, updated.version, changes, updated.state()));
    return Optional.of(updated);
  }

  public Municipality delete(final Instant now, final String triggeredBy) {
    final Municipality deleted = new Municipality(this.id, this.administrativeDivisionId,
        this.code, this.name, this.active, this.version + 1);
    deleted.registerEvent(MasterDataDomainEvent.deleted(ENTITY_TYPE, this.id.value().toString(),
        now, triggeredBy, deleted.version));
    return deleted;
  }

  private MunicipalityState state() {
    return new MunicipalityState(this.id.value(), this.administrativeDivisionId.value(),
        this.code, this.name, this.active);
  }

  @Override
  public MunicipalityId id() {
    return this.id;
  }

  public AdministrativeDivisionId administrativeDivisionId() {
    return this.administrativeDivisionId;
  }

  public String code() {
    return this.code;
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
