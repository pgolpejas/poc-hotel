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
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/municipalities")
@RequiredArgsConstructor
public class MunicipalityController {

  private final MunicipalityCommandHandler commandHandler;
  private final MunicipalityQueryHandler queryHandler;

  @GetMapping("/{id}")
  public ResponseEntity<MunicipalityResponse> getById(@PathVariable final UUID id) {
    return ResponseEntity.ok(this.toResponse(this.queryHandler.getById(id)));
  }

  @GetMapping
  public ResponseEntity<PageResponse<MunicipalityResponse>> findPage(
      @RequestParam(defaultValue = "0") final int page,
      @RequestParam(defaultValue = "20") final int size,
      @RequestParam(defaultValue = "id") final String sortBy,
      @RequestParam(defaultValue = "ASC") final SortDirection direction,
      @RequestParam(required = false) final UUID administrativeDivisionId,
      @RequestParam(required = false) final String code,
      @RequestParam(required = false) final String name,
      @RequestParam(required = false) final Boolean active) {
    final PageCriteria criteria = new PageCriteria(page, size, sortBy, direction);
    final PageResult<Municipality> result = this.queryHandler.findPage(
        new MunicipalityFilter(administrativeDivisionId, code, name, active), criteria);
    return ResponseEntity.ok(new PageResponse<>(result.data().stream().map(this::toResponse).toList(),
        new PageMetadata(result.page(), result.size(), result.totalElements(), result.totalPages())));
  }

  @PostMapping
  public ResponseEntity<ResourceIdResponse> create(
      @Valid @RequestBody final CreateMunicipalityCommand command) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ResourceIdResponse(this.commandHandler.create(command).toString()));
  }

  @PutMapping("/{id}")
  public ResponseEntity<ResourceIdResponse> update(@PathVariable final UUID id,
      @Valid @RequestBody final UpdateMunicipalityCommand command) {
    return ResponseEntity.ok(new ResourceIdResponse(this.commandHandler.update(id, command).toString()));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable final UUID id) {
    this.commandHandler.delete(id);
    return ResponseEntity.noContent().build();
  }

  private MunicipalityResponse toResponse(final Municipality municipality) {
    return new MunicipalityResponse(municipality.id().value(),
        municipality.administrativeDivisionId().value(), municipality.code(), municipality.name(),
        municipality.active(), municipality.version());
  }
}
