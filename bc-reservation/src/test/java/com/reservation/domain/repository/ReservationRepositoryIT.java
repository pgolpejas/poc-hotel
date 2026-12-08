package com.reservation.domain.repository;

import com.hotel.core.domain.dto.Criteria;
import com.hotel.core.domain.dto.PaginationResponse;
import com.hotel.core.infrastructure.database.audit.AuditFilters;
import com.reservation.domain.id.reservation.GuestId;
import com.reservation.domain.id.reservation.HotelRefId;
import com.reservation.domain.id.reservation.ReservationDates;
import com.reservation.domain.id.reservation.ReservationId;
import com.reservation.domain.id.reservation.ReservationStatus;
import com.reservation.domain.model.Reservation;
import com.reservation.domain.model.ReservationCandidate;
import com.reservation.domain.model.RoomTypeInventory;
import com.reservation.domain.exception.ReservationConflictException;
import com.reservation.domain.id.inventory.InventoryDate;
import com.reservation.domain.id.inventory.InventoryUnits;
import com.reservation.domain.id.inventory.RoomTypeInventoryId;
import com.reservation.domain.usecase.CreateReservationCommand;
import com.reservation.domain.repository.RoomTypeInventoryRepository;
import com.reservation.utils.BaseITTest;
import org.assertj.core.api.Assertions;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationRepositoryIT extends BaseITTest {

  private static Reservation newReservation(final UUID id, final UUID hotelId, final Integer roomTypeId,
      final UUID guestId, final LocalDate start, final LocalDate end, final String status) {
    return Reservation.create(new ReservationId(id), new Reservation.Details(new HotelRefId(hotelId),
        roomTypeId, new GuestId(guestId), new ReservationDates(start, end),
        status == null ? null : new ReservationStatus(status)), java.time.Instant.now(), "it-user");
  }


	@Autowired
	private ReservationRepository reservationRepository;

	@Autowired
	private RoomTypeInventoryRepository roomTypeInventoryRepository;

	@Autowired
	private CreateReservationCommand createReservationCommand;

	@Nested
	class Create {

		@Test
		void when_reservation_is_ok_should_create_it() {
			final UUID hotelId = UUID.randomUUID();
			final Integer roomTypeId = 1;
			final UUID guestId = UUID.randomUUID();
			final Reservation reservation = newReservation(UUID.randomUUID(), hotelId, roomTypeId, guestId,
					LocalDate.now(), LocalDate.now(), "ON");
            ReservationRepositoryIT.this.reservationRepository.save(reservation);

			final Optional<Reservation> optSearch = ReservationRepositoryIT.this.reservationRepository.findById(reservation.id().value());

			assertTrue(optSearch.isPresent());
			Assertions.assertThat(optSearch.get().toString()).as("toString").isNotBlank();
			Assertions.assertThat(optSearch.get().id()).as("id").isEqualTo(reservation.id());
			Assertions.assertThat(optSearch.get().getAggregateId()).as("aggregateId")
					.isEqualTo(reservation.getAggregateId());
			Assertions.assertThat(optSearch.get().hotelId().value()).as("hotelId").isEqualTo(hotelId);
			Assertions.assertThat(optSearch.get().roomTypeId()).as("roomTypeId").isEqualTo(roomTypeId);
			Assertions.assertThat(optSearch.get().guest().value()).as("guestId").isEqualTo(guestId);
		}
	}

	@Nested
	class Search {

		@Test
		@Sql({"/sql/reservation/single.sql"})
		void when_reservation_filter_with_selection_should_return_it() {
			final String reservationId = "d7a97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", reservationId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<Reservation> pageResponse = ReservationRepositoryIT.this.reservationRepository.searchBySelection(criteria);

			Assertions.assertThat(pageResponse).as("pageResponse").isNotNull();
			Assertions.assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			Assertions.assertThat(pageResponse.data()).as("data").isNotEmpty();
			Assertions.assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId")
					.hasToString(reservationId);
			Assertions.assertThat(pageResponse.data().getFirst().status().value()).as("status")
					.isEqualTo("ON");

		}

		@Test
		@Sql({"/sql/reservation/single.sql"})
		void when_reservation_filter_should_return_it() {
			final String reservationId = "d7a97f69-7fa0-4301-b498-128d78860828";
			final String filter = String.format("id:'%s'", reservationId);
			final Criteria criteria = Criteria.builder().filters(filter).page(0).limit(10).sortBy("id")
					.sortDirection("ASC").build();

			final PaginationResponse<Reservation> pageResponse = ReservationRepositoryIT.this.reservationRepository.search(criteria);

			Assertions.assertThat(pageResponse).as("pageResponse").isNotNull();
			Assertions.assertThat(pageResponse.pagination()).as("pagination").isNotNull();
			Assertions.assertThat(pageResponse.data()).as("data").isNotEmpty();
			Assertions.assertThat(pageResponse.data().getFirst().getAggregateId()).as("aggregateId")
					.hasToString(reservationId);
		}
	}

	@Nested
	class SearchAudit {

		@Test
		void when_reservation_created_javers_audited_it_and_return_shadows() {
			final UUID id = UUID.randomUUID();
			final UUID hotelId = UUID.randomUUID();
			final Integer roomTypeId = 1;
			final UUID guestId = UUID.randomUUID();
			final Reservation reservation = newReservation(id, hotelId, roomTypeId, guestId,
					LocalDate.now(), LocalDate.now(), "ON");
            ReservationRepositoryIT.this.reservationRepository.save(reservation);

			final Reservation reservationUpdate = ReservationRepositoryIT.this.reservationRepository.findById(id)
					.orElseThrow()
					.update(roomTypeId, new GuestId(guestId),
							new ReservationDates(LocalDate.now().plusDays(3), LocalDate.now().plusMonths(1)),
							new ReservationStatus("ON"), Instant.now(), "it-user")
					.orElseThrow();
            ReservationRepositoryIT.this.reservationRepository.save(reservationUpdate);

			final Reservation reservationUpdate2 = ReservationRepositoryIT.this.reservationRepository.findById(id)
					.orElseThrow()
					.update(roomTypeId, new GuestId(guestId),
							new ReservationDates(LocalDate.now().plusDays(4), LocalDate.now().plusMonths(2)),
							new ReservationStatus("ON"), Instant.now(), "it-user")
					.orElseThrow();
            ReservationRepositoryIT.this.reservationRepository.save(reservationUpdate2);

            ReservationRepositoryIT.this.reservationRepository.delete(reservationUpdate2);

			final AuditFilters filters = AuditFilters.builder().id(id)
					.from(Instant.now().atZone(ZoneOffset.UTC).minusYears(1).toInstant())
					.to(Instant.now().atZone(ZoneOffset.UTC).plusDays(1).toInstant()).build();
			final List<Reservation> plannedProductList = ReservationRepositoryIT.this.reservationRepository
					.findAuditByFilters(filters, 10);

			assertThat(plannedProductList).hasSize(3);

		}
	}

	@Nested
	class Concurrency {

		@Test
		void concurrent_reservations_cannot_oversell_inventory() throws Exception {
			final UUID hotelId = UUID.randomUUID();
			final Integer roomTypeId = 1;
			final LocalDate date = LocalDate.now().plusDays(30);
			final UUID inventoryId = UUID.randomUUID();
			final UUID firstReservationId = UUID.randomUUID();
			final UUID secondReservationId = UUID.randomUUID();
			final UUID guestId = UUID.randomUUID();
			ReservationRepositoryIT.this.roomTypeInventoryRepository.save(RoomTypeInventory.create(
					new RoomTypeInventoryId(inventoryId),
					new RoomTypeInventory.Details(new HotelRefId(hotelId), roomTypeId,
							new InventoryDate(date), new InventoryUnits(1), new InventoryUnits(0)),
					Instant.now(), "it-user"));

			final CountDownLatch ready = new CountDownLatch(2);
			final CountDownLatch start = new CountDownLatch(1);
			final ExecutorService executor = Executors.newFixedThreadPool(2);
			try {
				final Future<Boolean> first = executor.submit(() -> tryCreateReservation(ready, start,
						new ReservationCandidate(firstReservationId, hotelId, roomTypeId, guestId,
								date, date, "ON")));
				final Future<Boolean> second = executor.submit(() -> tryCreateReservation(ready, start,
						new ReservationCandidate(secondReservationId, hotelId, roomTypeId, guestId,
								date, date, "ON")));

				assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
				start.countDown();
				assertThat(first.get(15, TimeUnit.SECONDS) ^ second.get(15, TimeUnit.SECONDS)).isTrue();
			} finally {
				start.countDown();
				executor.shutdownNow();
			}

			final RoomTypeInventory inventory =
					ReservationRepositoryIT.this.roomTypeInventoryRepository.findById(inventoryId).orElseThrow();
			assertThat(inventory.totalInventory()).isZero();
			assertThat(inventory.totalReserved()).isEqualTo(1);
			assertThat((ReservationRepositoryIT.this.reservationRepository.existsById(firstReservationId) ? 1 : 0)
					+ (ReservationRepositoryIT.this.reservationRepository.existsById(secondReservationId) ? 1 : 0))
					.isEqualTo(1);
		}

		private boolean tryCreateReservation(final CountDownLatch ready, final CountDownLatch start,
				final ReservationCandidate candidate) throws InterruptedException {
			ready.countDown();
			if (!start.await(5, TimeUnit.SECONDS)) {
				throw new IllegalStateException("Timed out waiting to start concurrent reservation");
			}
			try {
				ReservationRepositoryIT.this.createReservationCommand.createReservation(candidate);
				return true;
			} catch (ReservationConflictException _) {
				return false;
			}
		}
	}

}
