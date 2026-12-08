package com.reservation.application.usecase;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.reservation.domain.model.RoomTypeInventory;
import org.springframework.stereotype.Component;

@Component
public class RoomTypeInventoryAvailability {

  public boolean hasAvailability(
      final List<RoomTypeInventory> inventories, final LocalDate start, final LocalDate end) {
    final long days = ChronoUnit.DAYS.between(start, end) + 1;
    return days == inventories.size()
        && inventories.stream().allMatch(inventory -> inventory.totalInventory() > 0);
  }
}
