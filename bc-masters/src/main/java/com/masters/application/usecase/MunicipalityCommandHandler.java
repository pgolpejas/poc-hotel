package com.masters.application.usecase;

import com.masters.application.command.CreateMunicipalityCommand;
import com.masters.application.command.UpdateMunicipalityCommand;
import com.masters.domain.error.MasterDataConflictException;
import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.repository.AdministrativeDivisionStore;
import com.masters.domain.repository.MunicipalityStore;
import com.masters.application.port.out.MasterDataEventPublisher;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MunicipalityCommandHandler {

  private static final String TRIGGERED_BY = "service:bc-masters";

  private final MunicipalityStore municipalityStore;
  private final AdministrativeDivisionStore divisionStore;
  private final MasterDataEventPublisher eventPublisher;
  private final Clock clock;

  @Transactional
  public UUID create(final CreateMunicipalityCommand command) {
    final AdministrativeDivisionId divisionId =
        new AdministrativeDivisionId(command.administrativeDivisionId());
    this.divisionStore.findById(divisionId)
        .orElseThrow(() -> new MasterDataNotFoundException(
            "Administrative division", divisionId.value().toString()));
    if (this.municipalityStore.existsByAdministrativeDivisionIdAndCode(divisionId, command.code())) {
      throw new MasterDataConflictException(
          "Municipality code already exists for administrative division: " + command.code());
    }
    final Municipality municipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        divisionId, command.code(), command.name(), command.active(), this.clock.instant(), TRIGGERED_BY);
    this.municipalityStore.save(municipality);
    this.publish(municipality);
    return municipality.id().value();
  }

  @Transactional
  public UUID update(final UUID idValue, final UpdateMunicipalityCommand command) {
    final MunicipalityId id = new MunicipalityId(idValue);
    final Municipality existing = this.municipalityStore.findById(id)
        .orElseThrow(() -> new MasterDataNotFoundException("Municipality", idValue.toString()));
    if (this.municipalityStore.existsByAdministrativeDivisionIdAndCodeAndIdNot(
        existing.administrativeDivisionId(), command.code(), id)) {
      throw new MasterDataConflictException(
          "Municipality code already exists for administrative division: " + command.code());
    }
    existing.update(command.code(), command.name(), command.active(), this.clock.instant(), TRIGGERED_BY)
        .ifPresent(updated -> {
          this.municipalityStore.save(updated);
          this.publish(updated);
        });
    return idValue;
  }

  @Transactional
  public void delete(final UUID idValue) {
    final MunicipalityId id = new MunicipalityId(idValue);
    final Municipality existing = this.municipalityStore.findById(id)
        .orElseThrow(() -> new MasterDataNotFoundException("Municipality", idValue.toString()));
    final Municipality deleted = existing.delete(this.clock.instant(), TRIGGERED_BY);
    this.municipalityStore.delete(id);
    this.publish(deleted);
  }

  private void publish(final Municipality municipality) {
    municipality.domainEvents().forEach(this.eventPublisher::publish);
  }
}
