package com.reservation.domain.repository;

import com.hotel.core.domain.dto.Criteria;
import com.hotel.core.domain.dto.PaginationResponse;
import com.hotel.core.infrastructure.database.audit.AuditFilters;
import com.reservation.domain.id.inventory.InventoryDate;
import com.reservation.domain.id.inventory.InventoryUnits;
import com.reservation.domain.id.inventory.RoomTypeInventoryId;
import com.reservation.domain.id.reservation.HotelRefId;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.utils.BaseITTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomTypeInventoryRepositoryIT extends BaseITTest {

  private static final UUID HOTEL_ID = UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828");

  private static RoomTypeInventory newRoomTypeInventory(final UUID id, final LocalDate date,
      final long totalInventory, final long totalReserved) {
    return RoomTypeInventory.create(new RoomTypeInventoryId(id),
        new RoomTypeInventory.Details(new HotelRefId(HOTEL_ID), 1, new InventoryDate(date),
            new InventoryUnits(totalInventory), new InventoryUnits(totalReserved)),
        java.time.Instant.now(), "it-user");
  }


	@Autowired
	private RoomTypeInventoryRepository roomTypeInventoryRepository;

	@Nested
 class Create {

		@Test
		void when_roomTypeInventory_is_ok_should_create_it() {
			final RoomTypeInventory roomTypeInventory = newRoomTypeInventory(UUID.randomUUID(),
					LocalDate.now(), 1, 1);
			RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.save(roomTypeInventory);

			final Optional<RoomTypeInventory> optSearch = RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository
					.findById(roomTypeInventory.id().value());

			assertTrue(optSearch.isPresent());
			assertThat(optSearch.get().toString()).as("toString").isNotBlank();
			assertThat(optSearch.get().id()).as("id").isEqualTo(roomTypeInventory.id());
			assertThat(optSearch.get().getAggregateId()).as("aggregateId")
					.isEqualTo(roomTypeInventory.getAggregateId());
			assertThat(optSearch.get().hotelId().value()).as("hotelId")
					.isEqualTo(roomTypeInventory.hotelId().value());
			assertThat(optSearch.get().roomTypeId()).as("roomTypeId")
					.isEqualTo(roomTypeInventory.roomTypeId());
			assertThat(optSearch.get().totalInventory()).as("totalInventory")
					.isEqualTo(roomTypeInventory.totalInventory());
			assertThat(optSearch.get().totalReserved()).as("totalReserved")
					.isEqualTo(roomTypeInventory.totalReserved());
		}
	}

	@Nested
	class Search {

		@Test
		@Sql({"/sql/roomTypeInventory/single.sql"})
		void when_roomTypeInventory_filter_with_selection_should_return_it() {
			final String roomTypeInventoryId = "c1a97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", roomTypeInventoryId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<RoomTypeInventory> pageResponse = RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository
					.searchBySelection(criteria);

			assertThat(pageResponse).as("pageResponse").isNotNull();
			assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			assertThat(pageResponse.data()).as("data").isNotEmpty();
			assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId")
					.hasToString(roomTypeInventoryId);
			assertThat(pageResponse.data().getFirst().totalInventory()).as("totalInventory").isEqualTo(10);
			assertThat(pageResponse.data().getFirst().totalReserved()).as("totalReserved").isEqualTo(1);

		}

		@Test
		@Sql({"/sql/roomTypeInventory/single.sql"})
		void when_roomTypeInventory_filter_should_return_it() {
			final String roomTypeInventoryId = "c1a97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", roomTypeInventoryId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<RoomTypeInventory> pageResponse = RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository
					.search(criteria);

			assertThat(pageResponse).as("pageResponse").isNotNull();
			assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			assertThat(pageResponse.data()).as("data").isNotEmpty();
			assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId")
					.hasToString(roomTypeInventoryId);
			assertThat(pageResponse.data().getFirst().totalInventory()).as("totalInventory").isEqualTo(10);
			assertThat(pageResponse.data().getFirst().totalReserved()).as("totalReserved").isEqualTo(1);
		}
	}

	@Nested
	class SearchAudit {

		@Test
		void when_roomTypeInventory_created_javers_audited_it_and_return_shadows() {
			final UUID id = UUID.randomUUID();
			final RoomTypeInventory roomTypeInventory = newRoomTypeInventory(id, LocalDate.now(), 1, 1);
			RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.save(roomTypeInventory);

			final RoomTypeInventory roomTypeInventoryUpdate =
					RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.findById(id).orElseThrow()
							.update(new InventoryUnits(2), new InventoryUnits(1), Instant.now(), "it-user")
							.orElseThrow();
			RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.save(roomTypeInventoryUpdate);

			final RoomTypeInventory roomTypeInventoryUpdate2 =
					RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.findById(id).orElseThrow()
							.update(new InventoryUnits(2), new InventoryUnits(2), Instant.now(), "it-user")
							.orElseThrow();
			RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.save(roomTypeInventoryUpdate2);

			RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository.delete(roomTypeInventoryUpdate2);

			final AuditFilters filters = AuditFilters.builder().id(id)
					.from(Instant.now().atZone(ZoneOffset.UTC).minusYears(1).toInstant())
					.to(Instant.now().atZone(ZoneOffset.UTC).plusDays(1).toInstant()).build();
			final List<RoomTypeInventory> plannedProductList = RoomTypeInventoryRepositoryIT.this.roomTypeInventoryRepository
					.findAuditByFilters(filters, 10);

			assertThat(plannedProductList).hasSize(3);

		}
	}

}
