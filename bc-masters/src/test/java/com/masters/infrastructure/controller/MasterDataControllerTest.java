package com.masters.infrastructure.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.masters.application.command.CreateAdministrativeDivisionCommand;
import com.masters.application.command.CreateCountryCommand;
import com.masters.application.command.CreateMunicipalityCommand;
import com.masters.application.command.UpdateAdministrativeDivisionCommand;
import com.masters.application.command.UpdateCountryCommand;
import com.masters.application.command.UpdateMunicipalityCommand;
import com.masters.application.usecase.AdministrativeDivisionCommandHandler;
import com.masters.application.usecase.AdministrativeDivisionQueryHandler;
import com.masters.application.usecase.CountryCommandHandler;
import com.masters.application.usecase.CountryQueryHandler;
import com.masters.application.usecase.MunicipalityCommandHandler;
import com.masters.application.usecase.MunicipalityQueryHandler;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.event.MasterDataEventContext;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.openapi.model.AdministrativeDivisionResponse;
import com.masters.openapi.model.CountryResponse;
import com.masters.openapi.model.CreateAdministrativeDivisionRequest;
import com.masters.openapi.model.CreateCountryRequest;
import com.masters.openapi.model.CreateMunicipalityRequest;
import com.masters.openapi.model.MunicipalityResponse;
import com.masters.openapi.model.ResourceIdResponse;
import com.masters.openapi.model.SortDirection;
import com.masters.openapi.model.UpdateAdministrativeDivisionRequest;
import com.masters.openapi.model.UpdateCountryRequest;
import com.masters.openapi.model.UpdateMunicipalityRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class MasterDataControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-07T10:15:30Z");

  @Test
  void countryControllerMapsGeneratedApiModelsToCommandsAndResponses() {
    final CountryCommandHandler commands = mock(CountryCommandHandler.class);
    final CountryQueryHandler queries = mock(CountryQueryHandler.class);
    final CountryController controller = new CountryController(commands, queries);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    when(queries.getById("ES")).thenReturn(country);
    when(queries.findPage(any(CountryFilter.class), any(PageCriteria.class)))
        .thenReturn(new PageResult<>(List.of(country), 0, 10, 1));
    when(commands.create(any(CreateCountryCommand.class))).thenReturn("ES");
    when(commands.update(any(String.class), any(UpdateCountryCommand.class))).thenReturn("ES");

    assertThat(controller.getCountry("ES").getBody())
        .isEqualTo(new CountryResponse("ES", "ESP", "Spain", true, 0));
    final var page = controller.findCountries(0, 10, "isoAlpha2", SortDirection.ASC,
        null, null, null, true).getBody();
    assertThat(page.getData()).containsExactly(new CountryResponse("ES", "ESP", "Spain", true, 0));
    assertThat(page.getPagination().getPage()).isZero();
    assertThat(page.getPagination().getSize()).isEqualTo(10);
    assertThat(page.getPagination().getTotalElements()).isEqualTo(1);
    assertThat(page.getPagination().getTotalPages()).isEqualTo(1);
    assertThat(controller.createCountry(new CreateCountryRequest("ES", "ESP", "Spain", true))
        .getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(controller.updateCountry("ES", new UpdateCountryRequest("ESP", "Spain", true)).getBody())
        .isEqualTo(new ResourceIdResponse("ES"));
    assertThat(controller.deleteCountry("ES").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    verify(commands).create(new CreateCountryCommand("ES", "ESP", "Spain", true));
    verify(commands).update("ES", new UpdateCountryCommand("ESP", "Spain", true));
    verify(commands).delete("ES");
  }

  @Test
  void administrativeDivisionControllerMapsGeneratedApiModelsToCommandsAndResponses() {
    final AdministrativeDivisionCommandHandler commands = mock(AdministrativeDivisionCommandHandler.class);
    final AdministrativeDivisionQueryHandler queries = mock(AdministrativeDivisionQueryHandler.class);
    final AdministrativeDivisionController controller =
        new AdministrativeDivisionController(commands, queries);
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "MAD", "Madrid",
        1, true, new MasterDataEventContext(NOW, "test"));
    when(queries.getById(division.id().value())).thenReturn(division);
    when(queries.findPage(any(AdministrativeDivisionFilter.class), any(PageCriteria.class)))
        .thenReturn(new PageResult<>(List.of(division), 0, 10, 1));
    when(commands.create(any(CreateAdministrativeDivisionCommand.class))).thenReturn(division.id().value());
    when(commands.update(any(UUID.class), any(UpdateAdministrativeDivisionCommand.class)))
        .thenReturn(division.id().value());

    assertThat(controller.getAdministrativeDivision(division.id().value()).getBody()).isEqualTo(
        new AdministrativeDivisionResponse(division.id().value(), "ES", "MAD", "Madrid", 1, true, 0));
    assertThat(controller.findAdministrativeDivisions(0, 10, "id", SortDirection.ASC,
        "ES", null, null, null, true).getBody().getData())
        .extracting(AdministrativeDivisionResponse::getId).containsExactly(division.id().value());
    final CreateAdministrativeDivisionRequest createRequest =
        new CreateAdministrativeDivisionRequest("ES", "MAD", "Madrid", 1, true);
    assertThat(controller.createAdministrativeDivision(createRequest).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    final UpdateAdministrativeDivisionRequest updateRequest =
        new UpdateAdministrativeDivisionRequest("MAD", "Madrid", 1, true);
    assertThat(controller.updateAdministrativeDivision(division.id().value(), updateRequest).getBody())
        .isEqualTo(new ResourceIdResponse(division.id().value().toString()));
    assertThat(controller.deleteAdministrativeDivision(division.id().value()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);
    verify(commands).create(new CreateAdministrativeDivisionCommand("ES", "MAD", "Madrid", 1, true));
    verify(commands).update(division.id().value(),
        new UpdateAdministrativeDivisionCommand("MAD", "Madrid", 1, true));
    verify(commands).delete(division.id().value());
  }

  @Test
  void municipalityControllerMapsGeneratedApiModelsToCommandsAndResponses() {
    final MunicipalityCommandHandler commands = mock(MunicipalityCommandHandler.class);
    final MunicipalityQueryHandler queries = mock(MunicipalityQueryHandler.class);
    final MunicipalityController controller = new MunicipalityController(commands, queries);
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(UUID.randomUUID());
    final Municipality municipality = Municipality.create(new MunicipalityId(UUID.randomUUID()),
        divisionId, "MAD", "Madrid", true, NOW, "test");
    when(queries.getById(municipality.id().value())).thenReturn(municipality);
    when(queries.findPage(any(MunicipalityFilter.class), any(PageCriteria.class)))
        .thenReturn(new PageResult<>(List.of(municipality), 0, 10, 1));
    when(commands.create(any(CreateMunicipalityCommand.class))).thenReturn(municipality.id().value());
    when(commands.update(any(UUID.class), any(UpdateMunicipalityCommand.class)))
        .thenReturn(municipality.id().value());

    assertThat(controller.getMunicipality(municipality.id().value()).getBody()).isEqualTo(
        new MunicipalityResponse(municipality.id().value(), divisionId.value(), "MAD", "Madrid", true, 0));
    assertThat(controller.findMunicipalities(0, 10, "id", SortDirection.ASC, divisionId.value(),
        null, null, true).getBody().getData())
        .extracting(MunicipalityResponse::getId).containsExactly(municipality.id().value());
    final CreateMunicipalityRequest createRequest =
        new CreateMunicipalityRequest(divisionId.value(), "MAD", "Madrid", true);
    assertThat(controller.createMunicipality(createRequest).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    final UpdateMunicipalityRequest updateRequest = new UpdateMunicipalityRequest("MAD", "Madrid", true);
    assertThat(controller.updateMunicipality(municipality.id().value(), updateRequest).getBody())
        .isEqualTo(new ResourceIdResponse(municipality.id().value().toString()));
    assertThat(controller.deleteMunicipality(municipality.id().value()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);
    verify(commands).create(new CreateMunicipalityCommand(divisionId.value(), "MAD", "Madrid", true));
    verify(commands).update(municipality.id().value(), new UpdateMunicipalityCommand("MAD", "Madrid", true));
    verify(commands).delete(municipality.id().value());
  }
}
