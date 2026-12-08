package com.hotel.application.usecase;

import java.util.Optional;

import com.hotel.domain.exception.HotelNotFoundException;
import com.hotel.domain.model.Hotel;
import com.hotel.domain.model.HotelCandidate;
import com.hotel.domain.id.hotel.Address;
import com.hotel.domain.id.hotel.HotelName;
import com.hotel.domain.repository.HotelAddressMasterDataValidator;
import com.hotel.domain.repository.HotelRepository;
import com.hotel.domain.usecase.UpdateHotelCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class UpdateHotelCommandHandler implements UpdateHotelCommand {

  private final HotelRepository hotelRepository;
  private final HotelAddressMasterDataValidator masterDataValidator;

  @Transactional
  @Override
  public void updateHotel(final HotelCandidate candidate) {

    final Optional<Hotel> optionalHotel = this.hotelRepository.findById(candidate.hotelId().value());

    if (optionalHotel.isEmpty()) {
      throw new HotelNotFoundException("Hotel with id %s not found", candidate.id().toString());
    }
    final Hotel aggregate = optionalHotel.get();

    this.masterDataValidator.validate(candidate.country(), candidate.state(), candidate.city());
    aggregate.update(
        new HotelName(candidate.name()),
        new Address(candidate.address(), candidate.city(), candidate.state(), candidate.country(),
            candidate.postalCode()),
        java.time.Instant.now(), "system")
        .ifPresent(this.hotelRepository::save);
  }
}
