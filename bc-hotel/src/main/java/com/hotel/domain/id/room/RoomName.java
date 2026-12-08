package com.hotel.domain.id.room;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Room name value object: optional, max 100 chars. */
public record RoomName(String value) implements Serializable {

  public RoomName {
    DomainValidator.valueObject("RoomName").maxSize("name", value, 100).validate();
  }
}
