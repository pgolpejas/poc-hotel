package com.reservation.infrastructure.repository.converter;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.reservation.domain.model.AggregatedReservation.Reservation;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class AggregatedReservationConverter implements AttributeConverter<Reservation, String> {

  private final ObjectMapper objectMapper;

  public AggregatedReservationConverter() {
    this.objectMapper = JsonMapper.builder()
        
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, false)
                .build();
  }

  @Override
  public String convertToDatabaseColumn(Reservation attribute) {
    try {
      return this.objectMapper.writeValueAsString(attribute);
    } catch (final JacksonException e) {
      throw new IllegalArgumentException("Error converting Reservation to JSON", e);
    }
  }

  @Override
  public Reservation convertToEntityAttribute(String dbData) {
    try {
      return this.objectMapper.readValue(dbData, Reservation.class);
    } catch (final JacksonException e) {
      throw new IllegalArgumentException("Error converting JSON to Reservation", e);
    }
  }
}
