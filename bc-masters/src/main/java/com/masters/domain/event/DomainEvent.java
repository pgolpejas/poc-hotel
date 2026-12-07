package com.masters.domain.event;

import java.io.Serializable;

public interface DomainEvent extends Serializable {

  String getAggregateId();

  String getActionType();
}
