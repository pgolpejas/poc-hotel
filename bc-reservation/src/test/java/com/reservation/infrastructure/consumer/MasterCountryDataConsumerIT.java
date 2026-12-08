package com.reservation.infrastructure.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hotel.core.domain.exception.CustomValidationException;
import com.reservation.domain.repository.HotelCountryFilterValidator;
import com.reservation.infrastructure.repository.mongo.entity.MasterCountryDocument;
import com.reservation.infrastructure.repository.mongo.repository.MasterCountryMongoRepository;
import com.reservation.utils.BaseITTest;
import com.masters.event.v1.CountryEvent;
import com.masters.event.v1.CountryState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.support.MessageBuilder;

class MasterCountryDataConsumerIT extends BaseITTest {

  private static final String COUNTRY_ID = "ES";

  @Autowired
  private MasterCountryDataConsumer masterCountryDataConsumer;

  @Autowired
  private MasterCountryMongoRepository masterCountryMongoRepository;

  @Autowired
  private HotelCountryFilterValidator hotelCountryFilterValidator;

  @BeforeEach
  void cleanProjection() {
    this.masterCountryMongoRepository.deleteAll();
  }

  @AfterEach
  void clearProjection() {
    this.masterCountryMongoRepository.deleteAll();
  }

  @Test
  void consumes_country_events_and_validates_filter_from_mongo() {
    this.masterCountryDataConsumer.handleMasterCountry().accept(
        MessageBuilder.withPayload(this.countryEvent("CountryCreated", 0, true)).build());

    final MasterCountryDocument country =
        this.masterCountryMongoRepository.findById(COUNTRY_ID).orElseThrow();
    assertThat(country.getLookupAliases()).contains("es", "esp", "spain");
    this.hotelCountryFilterValidator.validate(java.util.Set.of("ES", "Spain"));

    this.masterCountryDataConsumer.handleMasterCountry().accept(
        MessageBuilder.withPayload(this.countryEvent("CountryUpdated", 1, false)).build());

    assertThatThrownBy(() -> this.hotelCountryFilterValidator.validate(java.util.Set.of("ES")))
        .isInstanceOf(CustomValidationException.class)
        .hasMessageContaining("ES");

    this.masterCountryDataConsumer.handleMasterCountry().accept(
        MessageBuilder.withPayload(this.countryEvent("CountryDeleted", 2, null)).build());

    assertThat(this.masterCountryMongoRepository.findById(COUNTRY_ID)).isEmpty();
  }

  private CountryEvent countryEvent(
      final String eventType, final int version, final Boolean active) {
    return CountryEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType(eventType)
        .setAggregateId(COUNTRY_ID)
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(version)
        .setChanges(List.of())
        .setState(active == null ? null : CountryState.newBuilder()
            .setIsoAlpha2(COUNTRY_ID)
            .setIsoAlpha3("ESP")
            .setName("Spain")
            .setActive(active)
            .build())
        .build();
  }
}
