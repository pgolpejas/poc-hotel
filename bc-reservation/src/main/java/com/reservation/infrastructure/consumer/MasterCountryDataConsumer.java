package com.reservation.infrastructure.consumer;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.hotel.inbox.InboxConsumer;
import com.masters.event.v1.CountryEvent;
import com.reservation.infrastructure.repository.mongo.entity.MasterCountryDocument;
import com.reservation.infrastructure.repository.mongo.repository.MasterCountryMongoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class MasterCountryDataConsumer {

  private final MasterCountryMongoRepository masterCountryMongoRepository;

  public MasterCountryDataConsumer(
      final MasterCountryMongoRepository masterCountryMongoRepository) {
    this.masterCountryMongoRepository = masterCountryMongoRepository;
  }

  @Bean
  @InboxConsumer(consumerId = "group-reservation-master-country-consumer", backend = InboxConsumer.Backend.MONGODB)
  public Consumer<Message<CountryEvent>> handleMasterCountry() {
    return message -> {
      final CountryEvent event = message.getPayload();
      final String id = this.requireValue(event.getAggregateId(), "aggregateId");
      final String eventType = event.getEventType().toString();
      if (eventType.endsWith("Deleted")) {
        this.requireDeletedState(event.getState(), eventType);
        this.masterCountryMongoRepository.findById(id)
            .filter(country -> country.getVersion() <= event.getVersion())
            .ifPresent(this.masterCountryMongoRepository::delete);
      } else {
        final var state = event.getState();
        if (state == null) {
          throw new IllegalArgumentException("Master country event must contain state: " + eventType);
        }
        final String isoAlpha2 = this.requireValue(state.getIsoAlpha2(), "isoAlpha2");
        final String isoAlpha3 = this.requireValue(state.getIsoAlpha3(), "isoAlpha3");
        final String name = this.requireValue(state.getName(), "name");
        final Boolean active = state.getActive();
        if (active == null) {
          throw new IllegalArgumentException("Master country event state must contain active");
        }

        this.masterCountryMongoRepository.findById(isoAlpha2)
            .filter(country -> country.getVersion() > event.getVersion())
            .orElseGet(() -> this.masterCountryMongoRepository.save(MasterCountryDocument.builder()
                .id(isoAlpha2)
                .isoAlpha3(isoAlpha3)
                .name(name)
                .active(active)
                .version(event.getVersion())
                .lookupAliases(aliases(isoAlpha2, isoAlpha3, name))
                .build()));
      }
      log.info("Consumed master country event {}", eventType);
    };
  }

  private void requireDeletedState(final Object state, final String eventType) {
    if (state != null) {
      throw new IllegalArgumentException("Deleted master country event must not contain state: " + eventType);
    }
  }

  private String requireValue(final CharSequence value, final String field) {
    if (value == null || value.toString().isBlank()) {
      throw new IllegalArgumentException("Master country event must contain " + field);
    }
    return value.toString();
  }

  private static Set<String> aliases(final String isoAlpha2, final String isoAlpha3, final String name) {
    return Arrays.stream(new String[] {isoAlpha2, isoAlpha3, name})
        .map(value -> value.strip().toLowerCase(Locale.ROOT))
        .collect(Collectors.toUnmodifiableSet());
  }
}
