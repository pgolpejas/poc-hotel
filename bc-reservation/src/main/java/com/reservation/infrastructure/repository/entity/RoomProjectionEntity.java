package com.reservation.infrastructure.repository.entity;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Id;
import lombok.Builder;
import lombok.Data;
import lombok.With;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.index.Indexed;

@Builder
@With
@Data
@RedisHash("Room")
public class RoomProjectionEntity implements Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  @Id
  private UUID id;

  @Indexed
  private UUID hotelId;

  private int version;

  private Integer roomTypeId;

  private String name;

  private int floor;

  private String roomNumber;

  private boolean available;
}
