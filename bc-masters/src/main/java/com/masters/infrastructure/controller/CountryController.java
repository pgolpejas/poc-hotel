package com.masters.infrastructure.controller;

import com.masters.application.command.CreateCountryCommand;
import com.masters.application.command.UpdateCountryCommand;
import com.masters.application.usecase.CountryCommandHandler;
import com.masters.application.usecase.CountryQueryHandler;
import com.masters.domain.model.Country;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.query.SortDirection;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/countries")
@RequiredArgsConstructor
public class CountryController {

  private final CountryCommandHandler commandHandler;
  private final CountryQueryHandler queryHandler;

  @GetMapping("/{countryId}")
  public ResponseEntity<CountryResponse> getById(@PathVariable final String countryId) {
    return ResponseEntity.ok(this.toResponse(this.queryHandler.getById(countryId)));
  }

  @GetMapping
  public ResponseEntity<PageResponse<CountryResponse>> findPage(
      @RequestParam(defaultValue = "0") final int page,
      @RequestParam(defaultValue = "20") final int size,
      @RequestParam(defaultValue = "isoAlpha2") final String sortBy,
      @RequestParam(defaultValue = "ASC") final SortDirection direction,
      @RequestParam(required = false) final String isoAlpha2,
      @RequestParam(required = false) final String isoAlpha3,
      @RequestParam(required = false) final String name,
      @RequestParam(required = false) final Boolean active) {
    final PageCriteria criteria = new PageCriteria(page, size, sortBy, direction);
    final PageResult<Country> result = this.queryHandler.findPage(
        new CountryFilter(isoAlpha2, isoAlpha3, name, active), criteria);
    return ResponseEntity.ok(new PageResponse<>(result.data().stream().map(this::toResponse).toList(),
        new PageMetadata(result.page(), result.size(), result.totalElements(), result.totalPages())));
  }

  @PostMapping
  public ResponseEntity<ResourceIdResponse> create(@Valid @RequestBody final CreateCountryCommand command) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ResourceIdResponse(this.commandHandler.create(command)));
  }

  @PutMapping("/{countryId}")
  public ResponseEntity<ResourceIdResponse> update(@PathVariable final String countryId,
      @Valid @RequestBody final UpdateCountryCommand command) {
    return ResponseEntity.ok(new ResourceIdResponse(this.commandHandler.update(countryId, command)));
  }

  @DeleteMapping("/{countryId}")
  public ResponseEntity<Void> delete(@PathVariable final String countryId) {
    this.commandHandler.delete(countryId);
    return ResponseEntity.noContent().build();
  }

  private CountryResponse toResponse(final Country country) {
    return new CountryResponse(country.id().value(), country.isoAlpha3(), country.name(),
        country.active(), country.version());
  }
}
