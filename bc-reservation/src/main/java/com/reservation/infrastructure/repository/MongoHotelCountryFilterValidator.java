package com.reservation.infrastructure.repository;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.hotel.core.domain.exception.CustomValidationException;
import com.reservation.domain.repository.HotelCountryFilterValidator;
import com.reservation.infrastructure.repository.mongo.entity.MasterCountryDocument;
import com.reservation.infrastructure.repository.mongo.repository.MasterCountryMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MongoHotelCountryFilterValidator implements HotelCountryFilterValidator {

  private final MasterCountryMongoRepository masterCountryMongoRepository;

  @Override
  public void validate(final Set<String> countries) {
    if (countries == null || countries.isEmpty()) {
      return;
    }

    final Map<String, String> requestedValues = countries.stream()
        .collect(Collectors.toMap(MongoHotelCountryFilterValidator::normalize, country -> country, (first, ignored) -> first));
    final Set<String> requestedAliases = requestedValues.keySet();
    final Set<String> activeAliases = this.masterCountryMongoRepository
        .findByActiveTrueAndLookupAliasesIn(requestedAliases).stream()
        .map(MasterCountryDocument::getLookupAliases)
        .flatMap(Collection::stream)
        .collect(Collectors.toSet());
    final Set<String> invalidCountries = requestedAliases.stream()
        .filter(country -> !activeAliases.contains(country))
        .collect(Collectors.toSet());

    if (!invalidCountries.isEmpty()) {
      final String invalidValues = invalidCountries.stream()
          .map(requestedValues::get)
          .sorted()
          .collect(Collectors.joining(", "));
      throw new CustomValidationException(
          String.format("Unknown or inactive hotelCountries: %s", invalidValues));
    }
  }

  private static String normalize(final String value) {
    return value.strip().toLowerCase(Locale.ROOT);
  }
}
