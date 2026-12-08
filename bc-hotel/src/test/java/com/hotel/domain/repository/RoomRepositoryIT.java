package com.hotel.domain.repository;

import com.hotel.core.domain.dto.Criteria;
import com.hotel.core.domain.dto.PaginationResponse;
import com.hotel.core.infrastructure.database.audit.AuditFilters;
import com.hotel.domain.id.hotel.HotelId;
import com.hotel.domain.id.room.RoomFloor;
import com.hotel.domain.id.room.RoomId;
import com.hotel.domain.id.room.RoomName;
import com.hotel.domain.id.room.RoomNumber;
import com.hotel.domain.model.RoomCandidate;
import com.hotel.domain.model.Room;
import com.hotel.utils.BaseITTest;
import com.hotel.domain.usecase.UpdateRoomCommand;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomRepositoryIT extends BaseITTest {

  private static Room newRoom(final UUID id, final Integer roomTypeId, final int floor, final String roomNumber,
      final String name, final boolean available) {
    return Room.create(new RoomId(id), new Room.Details(roomTypeId, new HotelId(HOTEL_ID),
        name == null ? null : new RoomName(name), new RoomFloor(floor), new RoomNumber(roomNumber),
        available), java.time.Instant.now(), "it-user");
  }


	private static final UUID HOTEL_ID = UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828");

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private UpdateRoomCommand updateRoomCommand;

	@Nested
	class Create {

		@Test
		@Sql({"/sql/hotel/single.sql"})
		void when_room_is_ok_should_create_it() {
			final Integer roomTypeId = 1;
			final Room room = newRoom(UUID.randomUUID(), roomTypeId, 1, "101", "Room", true);
            RoomRepositoryIT.this.roomRepository.save(room);

			final Optional<Room> optSearch = RoomRepositoryIT.this.roomRepository.findById(room.id().value());

			assertTrue(optSearch.isPresent());
			assertThat(optSearch.get().toString()).as("toString").isNotBlank();
			assertThat(optSearch.get().id()).as("id").isEqualTo(room.id());
			assertThat(optSearch.get().getAggregateId()).as("aggregateId").isEqualTo(room.getAggregateId());
			assertThat(optSearch.get().hotelId().value()).as("hotelId").isEqualTo(HOTEL_ID);
			assertThat(optSearch.get().roomTypeId()).as("roomTypeId").isEqualTo(roomTypeId);
			assertThat(optSearch.get().name()).as("name").isEqualTo(room.name());
			assertThat(optSearch.get().floor().value()).as("floor").isEqualTo(room.floor().value());
			assertThat(optSearch.get().roomNumber().value()).as("roomNumber").isEqualTo(room.roomNumber().value());
			assertThat(optSearch.get().available()).as("available").isEqualTo(room.available());
		}
	}

	@Nested
	class Search {

		@Test
		@Sql({"/sql/hotel/single.sql"})
		@Sql({"/sql/room/single.sql"})
		void when_room_filter_with_selection_should_return_it() {
			final String roomId = "d1b97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", roomId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<Room> pageResponse = RoomRepositoryIT.this.roomRepository.searchBySelection(criteria);

			assertThat(pageResponse).as("pageResponse").isNotNull();
			assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			assertThat(pageResponse.data()).as("data").isNotEmpty();
			assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId").hasToString(roomId);
			assertThat(pageResponse.data().getFirst().name().value()).as("name").isEqualTo("ROOM1_1_1");
			assertThat(pageResponse.data().getFirst().floor().value()).as("floor").isEqualTo(1);
			assertThat(pageResponse.data().getFirst().roomNumber().value()).as("roomNumber").isEqualTo("1");

		}

		@Test
		@Sql({"/sql/hotel/single.sql"})
		@Sql({"/sql/room/single.sql"})
		void when_room_filter_should_return_it() {
			final String roomId = "d1b97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", roomId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<Room> pageResponse = RoomRepositoryIT.this.roomRepository.search(criteria);

			assertThat(pageResponse).as("pageResponse").isNotNull();
			assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			assertThat(pageResponse.data()).as("data").isNotEmpty();
			assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId").hasToString(roomId);
			assertThat(pageResponse.data().getFirst().name().value()).as("name").isEqualTo("ROOM1_1_1");
			assertThat(pageResponse.data().getFirst().floor().value()).as("floor").isEqualTo(1);
			assertThat(pageResponse.data().getFirst().roomNumber().value()).as("roomNumber").isEqualTo("1");
		}
	}

	@Nested
	class SearchAudit {

		@Test
		@Sql({"/sql/hotel/single.sql"})
		void when_room_created_javers_audited_it_and_return_shadows() {
			final UUID id = UUID.randomUUID();
			final Integer roomTypeId = 1;
			final Room room = newRoom(id, roomTypeId, 1, "101", "Room", true);
            RoomRepositoryIT.this.roomRepository.save(room);

			final Room roomUpdate = RoomRepositoryIT.this.roomRepository.findById(id).orElseThrow()
					.update(new RoomName("Room1"), new RoomFloor(1), new RoomNumber("102"),
							Instant.now(), "it-user")
					.orElseThrow();
            RoomRepositoryIT.this.roomRepository.save(roomUpdate);

			final Room roomUpdate2 = RoomRepositoryIT.this.roomRepository.findById(id).orElseThrow()
					.update(new RoomName("Room31"), new RoomFloor(12), new RoomNumber("1032"),
							Instant.now(), "it-user")
					.orElseThrow();
            RoomRepositoryIT.this.roomRepository.save(roomUpdate2);

            RoomRepositoryIT.this.roomRepository.delete(room);

			final AuditFilters filters = AuditFilters.builder().id(id)
					.from(Instant.now().atZone(ZoneOffset.UTC).minusYears(1).toInstant())
					.to(Instant.now().atZone(ZoneOffset.UTC).plusDays(1).toInstant()).build();
			final List<Room> plannedProductList = RoomRepositoryIT.this.roomRepository.findAuditByFilters(filters, 10);

			assertThat(plannedProductList).hasSize(3);

		}
	}

	@Nested
	class Concurrency {

		@Test
		@Sql({"/sql/hotel/single.sql"})
		@Sql({"/sql/room/single.sql"})
		void concurrent_room_updates_are_serialized_and_advance_the_version() throws Exception {
			final UUID roomId = UUID.fromString("d1b97f69-7fa0-4301-b498-128d78860828");
			final Room room = RoomRepositoryIT.this.roomRepository.findById(roomId).orElseThrow();
			final CountDownLatch ready = new CountDownLatch(2);
			final CountDownLatch start = new CountDownLatch(1);
			final ExecutorService executor = Executors.newFixedThreadPool(2);
			try {
				final Future<Void> first = executor.submit(() -> {
					updateConcurrently(ready, start,
							new RoomCandidate(roomId, HOTEL_ID, room.roomTypeId(), "Concurrent A", 2, "A", true));
					return null;
				});
				final Future<Void> second = executor.submit(() -> {
					updateConcurrently(ready, start,
							new RoomCandidate(roomId, HOTEL_ID, room.roomTypeId(), "Concurrent B", 3, "B", true));
					return null;
				});

				assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
				start.countDown();
				first.get(15, TimeUnit.SECONDS);
				second.get(15, TimeUnit.SECONDS);
			} finally {
				start.countDown();
				executor.shutdownNow();
			}

			final Room updated = RoomRepositoryIT.this.roomRepository.findById(roomId).orElseThrow();
			assertThat(updated.version()).isEqualTo(room.version() + 2);
			if (updated.name().value().equals("Concurrent A")) {
				assertThat(updated.floor().value()).isEqualTo(2);
				assertThat(updated.roomNumber().value()).isEqualTo("A");
			} else {
				assertThat(updated.name().value()).isEqualTo("Concurrent B");
				assertThat(updated.floor().value()).isEqualTo(3);
				assertThat(updated.roomNumber().value()).isEqualTo("B");
			}
		}

		private void updateConcurrently(final CountDownLatch ready, final CountDownLatch start,
				final RoomCandidate candidate) throws InterruptedException {
			ready.countDown();
			if (!start.await(5, TimeUnit.SECONDS)) {
				throw new IllegalStateException("Timed out waiting to start concurrent room update");
			}
			RoomRepositoryIT.this.updateRoomCommand.updateRoom(candidate);
		}
	}

}
