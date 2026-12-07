package com.hotel.core.application.port.out;

import com.hotel.core.domain.ddd.DomainEvent;

public interface DomainEventPublisher {

  void publish(DomainEvent event);
}
