package com.hotel.application.usecase;

import com.hotel.domain.exception.HotelConflictException;
import com.hotel.domain.model.Hotel;
import com.hotel.domain.model.HotelCandidate;
import com.hotel.domain.repository.HotelAddressMasterDataValidator;
import com.hotel.domain.repository.HotelRepository;
import com.hotel.domain.usecase.CreateHotelCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CreateHotelCommandHandler implements CreateHotelCommand {

	private final HotelRepository hotelRepository;
	private final HotelAddressMasterDataValidator masterDataValidator;
	private final com.hotel.infrastructure.repository.mapper.HotelRepositoryMapper hotelRepositoryMapper;

	@Transactional
	@Override
	public void createHotel(final HotelCandidate candidate) {

		if (this.hotelRepository.existsById(candidate.id())) {
			throw new HotelConflictException("Hotel with id %s already exists", candidate.id().toString());
		}
		if (this.hotelRepository.existsByUK(candidate.name())) {
			throw new HotelConflictException("Hotel with name %s already exists", candidate.name());
		}

		this.masterDataValidator.validate(candidate.country(), candidate.state(), candidate.city());
		final Hotel newHotel = this.hotelRepositoryMapper.toAggregate(candidate);

		this.hotelRepository.save(newHotel);
	}

}
