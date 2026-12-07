package com.hotel.domain.usecase;

import com.hotel.domain.model.HotelCandidate;
import org.springframework.validation.annotation.Validated;

@Validated
public interface UpdateHotelCommand {

  void updateHotel(HotelCandidate candidate);
}
