package com.masters.domain.event;

import java.time.Instant;
import java.util.Objects;

public record MasterDataEventContext(Instant occurredOn, String triggeredBy) {

  public MasterDataEventContext {
    Objects.requireNonNull(occurredOn, "occurredOn");
    Objects.requireNonNull(triggeredBy, "triggeredBy");
  }
}
