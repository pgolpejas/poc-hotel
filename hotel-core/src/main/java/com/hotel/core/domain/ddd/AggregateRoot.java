package com.hotel.core.domain.ddd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generic aggregate root following the snapshot pattern: carries a typed id
 * and an always-present, unmodifiable list of domain events.
 *
 * @param <I> aggregate id type implementing {@link AggregateRootId}
 */
public abstract class AggregateRoot<I extends AggregateRootId<?>> {

  private List<DomainEvent> domainEvents = Collections.emptyList();

  /** Typed identity of the aggregate. */
  public abstract I id();

  /** Kept for the outbox pre-processor contract ({@code getAggregateId}). */
  public String getAggregateId() {
    return String.valueOf(this.id().value());
  }

  public final List<DomainEvent> domainEvents() {
    return Collections.unmodifiableList(this.domainEvents);
  }

  protected final void registerEvent(final DomainEvent event) {
    final List<DomainEvent> copy = new ArrayList<>(this.domainEvents);
    copy.add(event);
    this.domainEvents = Collections.unmodifiableList(copy);
  }

  /** Restores the aggregate with an initial event list (persistence path). */
  protected final void registerEvents(final List<DomainEvent> events) {
    this.domainEvents = Collections.unmodifiableList(events == null ? List.of() : List.copyOf(events));
  }
}
