package com.masters.application.usecase;

import com.masters.application.command.CreateCountryCommand;
import com.masters.application.command.UpdateCountryCommand;
import com.masters.domain.error.MasterDataConflictException;
import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.event.MasterDataDomainEvent;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.repository.CountryStore;
import com.masters.application.port.out.MasterDataEventPublisher;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CountryCommandHandler {

  private static final String TRIGGERED_BY = "service:bc-masters";

  private final CountryStore countryStore;
  private final MasterDataEventPublisher eventPublisher;
  private final Clock clock;

  @Transactional
  public String create(final CreateCountryCommand command) {
    final CountryId id = new CountryId(command.isoAlpha2());
    if (this.countryStore.findById(id).isPresent()) {
      throw new MasterDataConflictException("Country already exists: " + id.value());
    }
    if (this.countryStore.existsByIsoAlpha3(command.isoAlpha3())) {
      throw new MasterDataConflictException("ISO alpha-3 code already exists: " + command.isoAlpha3());
    }
    final Country country = Country.create(id, command.isoAlpha3(), command.name(),
        command.active(), this.clock.instant(), TRIGGERED_BY);
    this.countryStore.save(country);
    this.publish(country);
    return id.value();
  }

  @Transactional
  public String update(final String isoAlpha2, final UpdateCountryCommand command) {
    final CountryId id = new CountryId(isoAlpha2);
    final Country existing = this.countryStore.findById(id)
        .orElseThrow(() -> new MasterDataNotFoundException("Country", id.value()));
    if (this.countryStore.existsByIsoAlpha3AndIdNot(command.isoAlpha3(), id)) {
      throw new MasterDataConflictException("ISO alpha-3 code already exists: " + command.isoAlpha3());
    }
    existing.update(command.isoAlpha3(), command.name(), command.active(),
        this.clock.instant(), TRIGGERED_BY).ifPresent(updated -> {
          this.countryStore.save(updated);
          this.publish(updated);
        });
    return id.value();
  }

  @Transactional
  public void delete(final String isoAlpha2) {
    final CountryId id = new CountryId(isoAlpha2);
    final Country existing = this.countryStore.findById(id)
        .orElseThrow(() -> new MasterDataNotFoundException("Country", id.value()));
    final Country deleted = existing.delete(this.clock.instant(), TRIGGERED_BY);
    this.countryStore.delete(id);
    this.publish(deleted);
  }

  private void publish(final Country country) {
    country.domainEvents().forEach(this.eventPublisher::publish);
  }
}
