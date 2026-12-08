package com.masters.infrastructure.controller;

import com.masters.application.command.CreateAdministrativeDivisionCommand;
import com.masters.application.command.UpdateAdministrativeDivisionCommand;
import com.masters.application.usecase.AdministrativeDivisionCommandHandler;
import com.masters.application.usecase.AdministrativeDivisionQueryHandler;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.query.SortDirection;
import com.masters.openapi.api.AdministrativeDivisionApi;
import com.masters.openapi.model.AdministrativeDivisionPageResponse;
import com.masters.openapi.model.AdministrativeDivisionResponse;
import com.masters.openapi.model.CreateAdministrativeDivisionRequest;
import com.masters.openapi.model.ResourceIdResponse;
import com.masters.openapi.model.UpdateAdministrativeDivisionRequest;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdministrativeDivisionController implements AdministrativeDivisionApi {

  private final AdministrativeDivisionCommandHandler commandHandler;
  private final AdministrativeDivisionQueryHandler queryHandler;

  @Override
  public ResponseEntity<AdministrativeDivisionResponse> getAdministrativeDivision(final UUID id) {
    return ResponseEntity.ok(this.toResponse(this.queryHandler.getById(id)));
  }

  @Override
  public ResponseEntity<AdministrativeDivisionPageResponse> findAdministrativeDivisions(
      final Integer page, final Integer size, final String sortBy,
      @Nullable final com.masters.openapi.model.SortDirection direction,
      @Nullable final String countryId, @Nullable final String code,
      @Nullable final String name, @Nullable final Integer divisionLevel,
      @Nullable final Boolean active) {
    final PageCriteria criteria = new PageCriteria(page, size, sortBy,
        direction == null ? SortDirection.ASC : SortDirection.valueOf(direction.getValue()));
    final PageResult<AdministrativeDivision> result = this.queryHandler.findPage(
        new AdministrativeDivisionFilter(countryId, code, name, divisionLevel, active), criteria);
    final List<AdministrativeDivisionResponse> data =
        result.data().stream().map(this::toResponse).toList();
    return ResponseEntity.ok(new AdministrativeDivisionPageResponse().data(data)
        .pagination(new com.masters.openapi.model.PageMetadata()
            .page(result.page())
            .size(result.size())
            .totalElements(result.totalElements())
            .totalPages(result.totalPages())));
  }

  @Override
  public ResponseEntity<ResourceIdResponse> createAdministrativeDivision(
      final CreateAdministrativeDivisionRequest request) {
    final CreateAdministrativeDivisionCommand command = new CreateAdministrativeDivisionCommand(
        request.getCountryId(), request.getCode(), request.getName(),
        request.getDivisionLevel(), request.getActive());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ResourceIdResponse().id(this.commandHandler.create(command).toString()));
  }

  @Override
  public ResponseEntity<ResourceIdResponse> updateAdministrativeDivision(
      final UUID id, final UpdateAdministrativeDivisionRequest request) {
    final UpdateAdministrativeDivisionCommand command = new UpdateAdministrativeDivisionCommand(
        request.getCode(), request.getName(), request.getDivisionLevel(), request.getActive());
    return ResponseEntity.ok(
        new ResourceIdResponse().id(this.commandHandler.update(id, command).toString()));
  }

  @Override
  public ResponseEntity<Void> deleteAdministrativeDivision(final UUID id) {
    this.commandHandler.delete(id);
    return ResponseEntity.noContent().build();
  }

  private AdministrativeDivisionResponse toResponse(final AdministrativeDivision division) {
    return new AdministrativeDivisionResponse()
        .id(division.id().value())
        .countryId(division.countryId().value())
        .code(division.code())
        .name(division.name())
        .divisionLevel(division.divisionLevel())
        .active(division.active())
        .version(division.version());
  }
}
