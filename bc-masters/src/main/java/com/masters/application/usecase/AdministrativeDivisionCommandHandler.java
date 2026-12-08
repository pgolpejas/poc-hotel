package com.masters.application.usecase;

import com.masters.application.command.CreateAdministrativeDivisionCommand;
import com.masters.application.command.UpdateAdministrativeDivisionCommand;
import com.masters.domain.error.MasterDataConflictException;
import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.CountryId;
import com.masters.domain.repository.AdministrativeDivisionStore;
import com.masters.domain.repository.CountryStore;
import com.masters.application.port.out.MasterDataEventPublisher;
import com.masters.domain.event.MasterDataEventContext;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdministrativeDivisionCommandHandler {

  private static final String TRIGGERED_BY = "service:bc-masters";

  private final AdministrativeDivisionStore divisionStore;
  private final CountryStore countryStore;
  private final MasterDataEventPublisher eventPublisher;
  private final Clock clock;

  @Transactional
  public UUID create(final CreateAdministrativeDivisionCommand command) {
    final CountryId countryId = new CountryId(command.countryId());
    this.countryStore.findById(countryId)
        .orElseThrow(() -> new MasterDataNotFoundException("Country", countryId.value()));
    if (this.divisionStore.existsByCountryIdAndCode(countryId, command.code())) {
      throw new MasterDataConflictException("Division code already exists for country: " + command.code());
    }
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), countryId, command.code(), command.name(),
        command.divisionLevel(), command.active(),
        new MasterDataEventContext(this.clock.instant(), TRIGGERED_BY));
    this.divisionStore.save(division);
    this.publish(division);
    return division.id().value();
  }

  @Transactional
  public UUID update(final UUID idValue, final UpdateAdministrativeDivisionCommand command) {
    final AdministrativeDivisionId id = new AdministrativeDivisionId(idValue);
    final AdministrativeDivision existing = this.divisionStore.findById(id)
        .orElseThrow(() -> new MasterDataNotFoundException("Administrative division", idValue.toString()));
    if (this.divisionStore.existsByCountryIdAndCodeAndIdNot(
        existing.countryId(), command.code(), id)) {
      throw new MasterDataConflictException("Division code already exists for country: " + command.code());
    }
    existing.update(command.code(), command.name(), command.divisionLevel(), command.active(),
        this.clock.instant(), TRIGGERED_BY).ifPresent(updated -> {
          this.divisionStore.save(updated);
          this.publish(updated);
        });
    return idValue;
  }

  @Transactional
  public void delete(final UUID idValue) {
    final AdministrativeDivisionId id = new AdministrativeDivisionId(idValue);
    final AdministrativeDivision existing = this.divisionStore.findById(id)
        .orElseThrow(() -> new MasterDataNotFoundException("Administrative division", idValue.toString()));
    final AdministrativeDivision deleted = existing.delete(this.clock.instant(), TRIGGERED_BY);
    this.divisionStore.delete(id);
    this.publish(deleted);
  }

  private void publish(final AdministrativeDivision division) {
    division.domainEvents().forEach(this.eventPublisher::publish);
  }
}
