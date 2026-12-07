package com.hotel.domain.repository;

import com.hotel.core.domain.dto.Criteria;
import com.hotel.core.domain.dto.PaginationResponse;
import com.hotel.core.infrastructure.database.audit.AuditFilters;
import com.hotel.domain.model.Hotel;
import com.hotel.domain.id.hotel.Address;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.hotel.HotelName;
import com.hotel.domain.id.hotel.HotelVersion;
import com.hotel.utils.BaseITTest;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotelRepositoryIT extends BaseITTest {

  private static Hotel newHotel(final UUID id, final String name, final String address, final String city,
      final String state, final String country, final String postalCode) {
    return Hotel.create(new HotelId(id), new HotelName(name),
        new Address(address, city, state, country, postalCode), java.time.Instant.now(), "it-user");
  }


	@Autowired
	private HotelRepository hotelRepository;

	@Nested
	class Create {

		@Test
		void when_hotel_is_ok_should_create_it() {
			final UUID hotelId = UUID.randomUUID();
			final Hotel hotel = newHotel(hotelId, "Hotel", "Address", "City", "State", "Country", "12345");
            HotelRepositoryIT.this.hotelRepository.save(hotel);

			final Optional<Hotel> optSearch = HotelRepositoryIT.this.hotelRepository.findById(hotelId);

			assertTrue(optSearch.isPresent());
			Assertions.assertThat(optSearch.get().toString()).as("toString").isNotBlank();
			Assertions.assertThat(optSearch.get().id().value()).as("id").isEqualTo(hotelId);
			Assertions.assertThat(optSearch.get().getAggregateId()).as("aggregateId")
					.isEqualTo(hotelId.toString());
			Assertions.assertThat(optSearch.get().name().value()).as("name").isEqualTo(hotel.name().value());
			Assertions.assertThat(optSearch.get().address().street()).as("address").isEqualTo(hotel.address().street());
			Assertions.assertThat(optSearch.get().address().city()).as("city").isEqualTo(hotel.address().city());
			Assertions.assertThat(optSearch.get().address().state()).as("state").isEqualTo(hotel.address().state());
			Assertions.assertThat(optSearch.get().address().country()).as("country").isEqualTo(hotel.address().country());
			Assertions.assertThat(optSearch.get().address().postalCode()).as("postalCode").isEqualTo(hotel.address().postalCode());
		}
	}

	@Nested
	class Search {

		@Test
		@Sql({"/sql/hotel/single.sql"})
		void when_hotel_filter_with_selection_should_return_it() {
			final String hotelId = "a1a97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", hotelId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<Hotel> pageResponse = HotelRepositoryIT.this.hotelRepository.searchBySelection(criteria);

			Assertions.assertThat(pageResponse).as("pageResponse").isNotNull();
			Assertions.assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			Assertions.assertThat(pageResponse.data()).as("data").isNotEmpty();
			Assertions.assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId")
					.hasToString(hotelId);
			Assertions.assertThat(pageResponse.data().getFirst().name().value()).as("name").isEqualTo("HOTEL_1");

		}

		@Test
		@Sql({"/sql/hotel/single.sql"})
		void when_hotel_filter_should_return_it() {
			final String hotelId = "a1a97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", hotelId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<Hotel> pageResponse = HotelRepositoryIT.this.hotelRepository.search(criteria);

			Assertions.assertThat(pageResponse).as("pageResponse").isNotNull();
			Assertions.assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			Assertions.assertThat(pageResponse.data()).as("data").isNotEmpty();
			Assertions.assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId")
					.hasToString(hotelId);
		}
	}

	@Nested
	class SearchAudit {

		@Test
		void when_hotel_created_javers_audited_it_and_return_shadows() {
			final UUID id = UUID.randomUUID();
			final Hotel hotel = newHotel(id, "Hotel", "Address", "City", "State", "Country", "12345");
            HotelRepositoryIT.this.hotelRepository.save(hotel);

			final Hotel hotelUpdate = HotelRepositoryIT.this.hotelRepository.findById(id).orElseThrow()
					.update(new HotelName("Hotel1"),
							new Address("Address1", "City11", "State1", "Country1", "123451"),
							Instant.now(), "it-user")
					.orElseThrow();
            HotelRepositoryIT.this.hotelRepository.save(hotelUpdate);

			final Hotel hotelUpdate2 = HotelRepositoryIT.this.hotelRepository.findById(id).orElseThrow()
					.update(new HotelName("Hotel14"),
							new Address("Address14", "City114", "State14", "Country144", "1234541"),
							Instant.now(), "it-user")
					.orElseThrow();
            HotelRepositoryIT.this.hotelRepository.save(hotelUpdate2);

            HotelRepositoryIT.this.hotelRepository.delete(hotelUpdate2);

			final AuditFilters filters = AuditFilters.builder().id(id)
					.from(Instant.now().atZone(ZoneOffset.UTC).minusYears(1).toInstant())
					.to(Instant.now().atZone(ZoneOffset.UTC).plusDays(1).toInstant()).build();
			final List<Hotel> plannedProductList = HotelRepositoryIT.this.hotelRepository.findAuditByFilters(filters,
					10);

			assertThat(plannedProductList).hasSize(3);

		}
	}

}
