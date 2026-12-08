package com.hotel.infrastructure.consumer;

import java.util.function.Consumer;

import com.hotel.inbox.InboxConsumer;
import com.hotel.infrastructure.repository.MasterDataProjectionStore;
import com.masters.event.v1.AdministrativeDivisionEvent;
import com.masters.event.v1.CountryEvent;
import com.masters.event.v1.MunicipalityEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class MasterDataConsumer {

  private static final String DELETED_SUFFIX = "Deleted";
  private static final String ACTIVE_FIELD = "active";

  private final MasterDataProjectionStore projectionStore;

  @Bean
  @InboxConsumer(consumerId = "group-hotel-master-country-consumer")
  public Consumer<Message<CountryEvent>> handleMasterCountry() {
    return message -> {
      final CountryEvent event = message.getPayload();
      if (event.getEventType().toString().endsWith(DELETED_SUFFIX)) {
        this.requireDeletedState(event.getState(), event.getEventType().toString());
        this.projectionStore.deleteCountry(event.getAggregateId().toString(), event.getVersion());
      } else {
        final var state = this.requireState(event.getState(), event.getEventType().toString());
        this.projectionStore.saveCountry(
            this.requireValue(state.getIsoAlpha2(), "isoAlpha2"),
            this.requireValue(state.getIsoAlpha3(), "isoAlpha3"),
            this.requireValue(state.getName(), "name"),
            this.requireValue(state.getActive(), ACTIVE_FIELD),
            event.getVersion());
      }
      log.info("Consumed master country event {}", event.getEventType());
    };
  }

  @Bean
  @InboxConsumer(consumerId = "group-hotel-master-administrative-division-consumer")
  public Consumer<Message<AdministrativeDivisionEvent>> handleMasterAdministrativeDivision() {
    return message -> {
      final AdministrativeDivisionEvent event = message.getPayload();
      if (event.getEventType().toString().endsWith(DELETED_SUFFIX)) {
        this.requireDeletedState(event.getState(), event.getEventType().toString());
        this.projectionStore.deleteAdministrativeDivision(
            event.getAggregateId().toString(), event.getVersion());
      } else {
        final var state = this.requireState(event.getState(), event.getEventType().toString());
        this.projectionStore.saveAdministrativeDivision(
            this.requireValue(state.getId(), "id"),
            this.requireValue(state.getCountryId(), "countryId"),
            this.requireValue(state.getCode(), "code"),
            this.requireValue(state.getName(), "name"),
            this.requireValue(state.getDivisionLevel(), "divisionLevel"),
            this.requireValue(state.getActive(), ACTIVE_FIELD),
            event.getVersion());
      }
      log.info("Consumed master administrative division event {}", event.getEventType());
    };
  }

  @Bean
  @InboxConsumer(consumerId = "group-hotel-master-municipality-consumer")
  public Consumer<Message<MunicipalityEvent>> handleMasterMunicipality() {
    return message -> {
      final MunicipalityEvent event = message.getPayload();
      if (event.getEventType().toString().endsWith(DELETED_SUFFIX)) {
        this.requireDeletedState(event.getState(), event.getEventType().toString());
        this.projectionStore.deleteMunicipality(event.getAggregateId().toString(), event.getVersion());
      } else {
        final var state = this.requireState(event.getState(), event.getEventType().toString());
        this.projectionStore.saveMunicipality(
            this.requireValue(state.getId(), "id"),
            this.requireValue(state.getAdministrativeDivisionId(), "administrativeDivisionId"),
            this.requireValue(state.getCode(), "code"),
            this.requireValue(state.getName(), "name"),
            this.requireValue(state.getActive(), ACTIVE_FIELD),
            event.getVersion());
      }
      log.info("Consumed master municipality event {}", event.getEventType());
    };
  }

  private <T> T requireState(final T state, final String eventType) {
    if (state == null) {
      throw new IllegalArgumentException("Master-data event must contain state: " + eventType);
    }
    return state;
  }

  private void requireDeletedState(final Object state, final String eventType) {
    if (state != null) {
      throw new IllegalArgumentException("Deleted master-data event must not contain state: " + eventType);
    }
  }

  private String requireValue(final CharSequence value, final String field) {
    if (value == null || value.toString().isBlank()) {
      throw new IllegalArgumentException("Master-data event state must contain " + field);
    }
    return value.toString();
  }

  private boolean requireValue(final Boolean value, final String field) {
    if (value == null) {
      throw new IllegalArgumentException("Master-data event state must contain " + field);
    }
    return value;
  }

  private int requireValue(final Integer value, final String field) {
    if (value == null) {
      throw new IllegalArgumentException("Master-data event state must contain " + field);
    }
    return value;
  }
}
