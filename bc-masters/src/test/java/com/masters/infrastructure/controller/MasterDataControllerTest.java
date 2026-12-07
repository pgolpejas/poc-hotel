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
import com.masters.domain.query.SortDirection;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class MasterDataControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-07T10:15:30Z");

  @Test
  void countryControllerMapsQueriesAndCommands() {
    final CountryCommandHandler commands = mock(CountryCommandHandler.class);
    final CountryQueryHandler queries = mock(CountryQueryHandler.class);
    final CountryController controller = new CountryController(commands, queries);
    final Country country = Country.create(new CountryId("ES"), "ESP", "Spain", true, NOW, "test");
    when(queries.getById("ES")).thenReturn(country);
    when(queries.findPage(any(CountryFilter.class), any(PageCriteria.class)))
        .thenReturn(new PageResult<>(List.of(country), 0, 10, 1));
    when(commands.create(any(CreateCountryCommand.class))).thenReturn("ES");
    when(commands.update(any(String.class), any(UpdateCountryCommand.class))).thenReturn("ES");

    assertThat(controller.getById("ES").getBody())
        .isEqualTo(new CountryResponse("ES", "ESP", "Spain", true, 0));
    final PageResponse<CountryResponse> page =
        controller.findPage(0, 10, "isoAlpha2", SortDirection.ASC, null, null, null, true).getBody();
    assertThat(page.data()).containsExactly(new CountryResponse("ES", "ESP", "Spain", true, 0));
    assertThat(page.pagination()).isEqualTo(new PageMetadata(0, 10, 1, 1));
    assertThat(controller.create(new CreateCountryCommand("ES", "ESP", "Spain", true)).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(controller.update("ES", new UpdateCountryCommand("ESP", "Spain", true)).getBody())
        .isEqualTo(new ResourceIdResponse("ES"));
    assertThat(controller.delete("ES").getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    verify(commands).delete("ES");
  }

  @Test
  void divisionControllerMapsQueriesAndCommands() {
    final AdministrativeDivisionCommandHandler commands = mock(AdministrativeDivisionCommandHandler.class);
    final AdministrativeDivisionQueryHandler queries = mock(AdministrativeDivisionQueryHandler.class);
    final AdministrativeDivisionController controller =
        new AdministrativeDivisionController(commands, queries);
    final AdministrativeDivision division = AdministrativeDivision.create(
        new AdministrativeDivisionId(UUID.randomUUID()), new CountryId("ES"), "MAD", "Madrid",
        1, true, NOW, "test");
    when(queries.getById(division.id().value())).thenReturn(division);
    when(queries.findPage(any(AdministrativeDivisionFilter.class), any(PageCriteria.class)))
        .thenReturn(new PageResult<>(List.of(division), 0, 10, 1));
    when(commands.create(any(CreateAdministrativeDivisionCommand.class))).thenReturn(division.id().value());
    when(commands.update(any(UUID.class), any(UpdateAdministrativeDivisionCommand.class)))
        .thenReturn(division.id().value());

    assertThat(controller.getById(division.id().value()).getBody()).isEqualTo(
        new AdministrativeDivisionResponse(division.id().value(), "ES", "MAD", "Madrid", 1, true, 0));
    assertThat(controller.findPage(0, 10, "id", SortDirection.ASC,
        "ES", null, null, null, true).getBody().data())
        .extracting(AdministrativeDivisionResponse::id).containsExactly(division.id().value());
    assertThat(controller.create(
        new CreateAdministrativeDivisionCommand("ES", "MAD", "Madrid", 1, true)).getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(controller.update(division.id().value(),
        new UpdateAdministrativeDivisionCommand("MAD", "Madrid", 1, true)).getBody())
        .isEqualTo(new ResourceIdResponse(division.id().value().toString()));
    assertThat(controller.delete(division.id().value()).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    verify(commands).delete(division.id().value());
  }

  @Test
  void municipalityControllerMapsQueriesAndCommands() {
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

    assertThat(controller.getById(municipality.id().value()).getBody()).isEqualTo(
        new MunicipalityResponse(municipality.id().value(), divisionId.value(), "MAD", "Madrid", true, 0));
    assertThat(controller.findPage(0, 10, "id", SortDirection.ASC, divisionId.value(),
        null, null, true).getBody().data())
        .extracting(MunicipalityResponse::id).containsExactly(municipality.id().value());
    assertThat(controller.create(new CreateMunicipalityCommand(
        divisionId.value(), "MAD", "Madrid", true)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(controller.update(municipality.id().value(),
        new UpdateMunicipalityCommand("MAD", "Madrid", true)).getBody())
        .isEqualTo(new ResourceIdResponse(municipality.id().value().toString()));
    assertThat(controller.delete(municipality.id().value()).getStatusCode())
        .isEqualTo(HttpStatus.NO_CONTENT);
    verify(commands).delete(municipality.id().value());
  }
}
