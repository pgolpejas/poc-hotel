package com.masters.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.masters.domain.error.InvalidMasterDataException;
import com.masters.domain.event.MasterDataEventContext;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MasterDataValidationTest {

  private static final Instant NOW = Instant.parse("2026-12-07T10:15:30Z");

  @Test
  void requiredTextTrimsValidValuesAndRejectsBlankOrOverlongValues() {
    assertThat(MasterDataValidation.requiredText("  Madrid  ", "name", 10)).isEqualTo("Madrid");
    assertThat(MasterDataValidation.requiredText("1234567890", "name", 10)).hasSize(10);
    assertThatThrownBy(() -> MasterDataValidation.requiredText(null, "name", 10))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> MasterDataValidation.requiredText("  ", "name", 10))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> MasterDataValidation.requiredText("12345678901", "name", 10))
        .isInstanceOf(InvalidMasterDataException.class);
  }

  @Test
  void numericValidationRejectsNonPositiveLevelsAndNegativeVersions() {
    assertThat(MasterDataValidation.positive(1, "level")).isEqualTo(1);
    assertThat(MasterDataValidation.nonNegative(0, "version")).isZero();
    assertThatThrownBy(() -> MasterDataValidation.positive(0, "level"))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> MasterDataValidation.nonNegative(-1, "version"))
        .isInstanceOf(InvalidMasterDataException.class);
  }

  @Test
  void typedIdsRejectInvalidValues() {
    assertThat(new CountryId("ES").value()).isEqualTo("ES");
    assertThatThrownBy(() -> new CountryId(null)).isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new CountryId("es")).isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new AdministrativeDivisionId(null))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> new MunicipalityId(null))
        .isInstanceOf(InvalidMasterDataException.class);
  }

  @Test
  void aggregateFactoriesAndRestorationEnforceTheirInvariants() {
    final UUID divisionUuid = UUID.randomUUID();
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(divisionUuid);
    final MunicipalityId municipalityId = new MunicipalityId(UUID.randomUUID());
    final CountryId countryId = new CountryId("ES");
    final MasterDataEventContext eventContext = new MasterDataEventContext(NOW, "test");
    final CountryId invalidCountryId = new CountryId("ES");
    final Municipality invalidMunicipality = Municipality.create(
        municipalityId, divisionId, "MAD", "Madrid", true, NOW, "test");

    assertThatThrownBy(() -> Country.create(invalidCountryId, "esp", "Spain", true, NOW, "test"))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> Country.restore(invalidCountryId, "ESP", "Spain", true, -1))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> AdministrativeDivision.create(
        divisionId, countryId, "MAD", "Madrid", 0, true, eventContext))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> AdministrativeDivision.restore(
        divisionId, countryId, "MAD", "Madrid", 1, true, -1))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> invalidMunicipality.update("MAD", " ", true, NOW, "test"))
        .isInstanceOf(InvalidMasterDataException.class);
    assertThatThrownBy(() -> Municipality.restore(
        municipalityId, divisionId, "MAD", "Madrid", true, -1))
        .isInstanceOf(InvalidMasterDataException.class);
  }
}
