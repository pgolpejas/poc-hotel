package com.masters.infrastructure.controller;

import com.masters.application.command.CreateMunicipalityCommand;
import com.masters.application.command.UpdateMunicipalityCommand;
import com.masters.application.usecase.MunicipalityCommandHandler;
import com.masters.application.usecase.MunicipalityQueryHandler;
import com.masters.domain.model.Municipality;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.query.SortDirection;
import com.masters.openapi.api.MunicipalityApi;
import com.masters.openapi.model.CreateMunicipalityRequest;
import com.masters.openapi.model.MunicipalityPageResponse;
import com.masters.openapi.model.MunicipalityResponse;
import com.masters.openapi.model.ResourceIdResponse;
import com.masters.openapi.model.UpdateMunicipalityRequest;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MunicipalityController implements MunicipalityApi {

  private final MunicipalityCommandHandler commandHandler;
  private final MunicipalityQueryHandler queryHandler;

  @Override
  public ResponseEntity<MunicipalityResponse> getMunicipality(final UUID id) {
    return ResponseEntity.ok(this.toResponse(this.queryHandler.getById(id)));
  }

  @Override
  public ResponseEntity<MunicipalityPageResponse> findMunicipalities(
      final Integer page, final Integer size, final String sortBy,
      @Nullable final com.masters.openapi.model.SortDirection direction,
      @Nullable final UUID administrativeDivisionId, @Nullable final String code,
      @Nullable final String name, @Nullable final Boolean active) {
    final PageCriteria criteria = new PageCriteria(page, size, sortBy,
        direction == null ? SortDirection.ASC : SortDirection.valueOf(direction.getValue()));
    final PageResult<Municipality> result = this.queryHandler.findPage(
        new MunicipalityFilter(administrativeDivisionId, code, name, active), criteria);
    final List<MunicipalityResponse> data = result.data().stream().map(this::toResponse).toList();
    return ResponseEntity.ok(new MunicipalityPageResponse().data(data)
        .pagination(new com.masters.openapi.model.PageMetadata()
            .page(result.page())
            .size(result.size())
            .totalElements(result.totalElements())
            .totalPages(result.totalPages())));
  }

  @Override
  public ResponseEntity<ResourceIdResponse> createMunicipality(final CreateMunicipalityRequest request) {
    final CreateMunicipalityCommand command = new CreateMunicipalityCommand(
        request.getAdministrativeDivisionId(), request.getCode(), request.getName(), request.getActive());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ResourceIdResponse().id(this.commandHandler.create(command).toString()));
  }

  @Override
  public ResponseEntity<ResourceIdResponse> updateMunicipality(
      final UUID id, final UpdateMunicipalityRequest request) {
    final UpdateMunicipalityCommand command = new UpdateMunicipalityCommand(
        request.getCode(), request.getName(), request.getActive());
    return ResponseEntity.ok(
        new ResourceIdResponse().id(this.commandHandler.update(id, command).toString()));
  }

  @Override
  public ResponseEntity<Void> deleteMunicipality(final UUID id) {
    this.commandHandler.delete(id);
    return ResponseEntity.noContent().build();
  }

  private MunicipalityResponse toResponse(final Municipality municipality) {
    return new MunicipalityResponse()
        .id(municipality.id().value())
        .administrativeDivisionId(municipality.administrativeDivisionId().value())
        .code(municipality.code())
        .name(municipality.name())
        .active(municipality.active())
        .version(municipality.version());
  }
}
