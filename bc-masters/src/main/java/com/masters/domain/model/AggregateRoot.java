package com.masters.domain.model;

import com.masters.domain.event.DomainEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class AggregateRoot<I> {

  private List<DomainEvent> domainEvents = Collections.emptyList();

  public abstract I id();

  public final List<DomainEvent> domainEvents() {
    return Collections.unmodifiableList(this.domainEvents);
  }

  protected final void registerEvent(final DomainEvent event) {
    final List<DomainEvent> events = new ArrayList<>(this.domainEvents);
    events.add(event);
    this.domainEvents = Collections.unmodifiableList(events);
  }
}
