package com.masters.application.port.out;

import com.masters.domain.event.DomainEvent;

public interface MasterDataEventPublisher {

  void publish(DomainEvent event);
}
