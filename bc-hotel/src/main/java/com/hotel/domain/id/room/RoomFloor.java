package com.hotel.domain.id.room;

import java.io.Serializable;

import com.hotel.core.domain.ddd.DomainValidator;

/** Floor value object: minimum -10 (basement levels allowed). */
public record RoomFloor(int value) implements Serializable {

  public static final int MIN = -10;

  public RoomFloor {
    DomainValidator.valueObject("RoomFloor")
        .isTrue("floor can not be less than " + MIN, value >= MIN)
        .validate();
  }
}
