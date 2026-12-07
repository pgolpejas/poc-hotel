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
import com.masters.openapi.api.CountryApi;
import com.masters.openapi.model.CountryPageResponse;
import com.masters.openapi.model.CountryResponse;
import com.masters.openapi.model.CreateCountryRequest;
import com.masters.openapi.model.ResourceIdResponse;
import com.masters.openapi.model.UpdateCountryRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CountryController implements CountryApi {

  private final CountryCommandHandler commandHandler;
  private final CountryQueryHandler queryHandler;

  @Override
  public ResponseEntity<CountryResponse> getCountry(final String countryId) {
    return ResponseEntity.ok(this.toResponse(this.queryHandler.getById(countryId)));
  }

  @Override
  public ResponseEntity<CountryPageResponse> findCountries(
      final Integer page, final Integer size, final String sortBy,
      @Nullable final com.masters.openapi.model.SortDirection direction,
      @Nullable final String isoAlpha2, @Nullable final String isoAlpha3,
      @Nullable final String name, @Nullable final Boolean active) {
    final PageCriteria criteria = new PageCriteria(page, size, sortBy,
        direction == null ? SortDirection.ASC : SortDirection.valueOf(direction.getValue()));
    final PageResult<Country> result = this.queryHandler.findPage(
        new CountryFilter(isoAlpha2, isoAlpha3, name, active), criteria);
    final List<CountryResponse> data = result.data().stream().map(this::toResponse).toList();
    return ResponseEntity.ok(new CountryPageResponse().data(data)
        .pagination(new com.masters.openapi.model.PageMetadata()
            .page(result.page())
            .size(result.size())
            .totalElements(result.totalElements())
            .totalPages(result.totalPages())));
  }

  @Override
  public ResponseEntity<ResourceIdResponse> createCountry(final CreateCountryRequest request) {
    final CreateCountryCommand command = new CreateCountryCommand(request.getIsoAlpha2(),
        request.getIsoAlpha3(), request.getName(), request.getActive());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ResourceIdResponse().id(this.commandHandler.create(command)));
  }

  @Override
  public ResponseEntity<ResourceIdResponse> updateCountry(
      final String countryId, final UpdateCountryRequest request) {
    final UpdateCountryCommand command = new UpdateCountryCommand(
        request.getIsoAlpha3(), request.getName(), request.getActive());
    return ResponseEntity.ok(new ResourceIdResponse().id(this.commandHandler.update(countryId, command)));
  }

  @Override
  public ResponseEntity<Void> deleteCountry(final String countryId) {
    this.commandHandler.delete(countryId);
    return ResponseEntity.noContent().build();
  }

  private CountryResponse toResponse(final Country country) {
    return new CountryResponse()
        .isoAlpha2(country.id().value())
        .isoAlpha3(country.isoAlpha3())
        .name(country.name())
        .active(country.active())
        .version(country.version());
  }
}
