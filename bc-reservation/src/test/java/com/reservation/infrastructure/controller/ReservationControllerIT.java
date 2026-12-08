package com.reservation.infrastructure.controller;

import static org.awaitility.Awaitility.await;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.hotel.core.infrastructure.database.audit.AuditFilters;
import com.reservation.openapi.model.CriteriaRequestDto;
import com.reservation.openapi.model.Pagination;
import com.reservation.openapi.model.ReservationDto;
import com.reservation.openapi.model.ReservationListResponse;
import com.reservation.openapi.model.ReservationPaginationResponse;
import com.reservation.utils.BaseITTest;
import com.reservation.utils.RequestUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

@AutoConfigureTestRestTemplate
class ReservationControllerIT extends BaseITTest {
  private static final String DELIMITER_PATH = "/";

  private static final String MAPPING = DELIMITER_PATH + "v1/hotel-reservation";

  private static final String FIND_BY_ID_PATH = DELIMITER_PATH + "{id}";

  private static final String DELETE_PATH = DELIMITER_PATH + "{id}";

  private static final String SEARCH_PATH = DELIMITER_PATH + "search";

  private static final String SEARCH_AUDIT_PATH = DELIMITER_PATH + "search-audit/{limit}";

  @Autowired
  protected TestRestTemplate restTemplate;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Nested
  class FindById {

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_reservation_exists_should_return_it() {
      final String reservationId = "d7a97f69-7fa0-4301-b498-128d78860828";

      final ResponseEntity<ReservationDto> response = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null),
          ReservationDto.class, reservationId);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final ReservationDto answer = response.getBody();
      Assertions.assertThat(answer).usingRecursiveComparison().isEqualTo(new ReservationDto()
          .id(UUID.fromString(reservationId)).version(0)
          .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828"))
          .roomTypeId(2).guestId(UUID.fromString("f1a97f69-7fa0-4301-b498-128d78860828"))
          .start(LocalDate.of(2024, 5, 1)).end(LocalDate.of(2024, 5, 1)).status("ON"));
    }

    @Test
    void when_reservation_not_exists_should_return_not_found() {
      final String reservationId = UUID.randomUUID().toString();

      final ResponseEntity<ReservationDto> response = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null),
          ReservationDto.class, reservationId);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  @Nested
  class Search {

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_reservations_exists_filter_and_should_return_it() {
      final String filter = "id:'d7a97f69-7fa0-4301-b498-128d78860828'";
      final CriteriaRequestDto criteria = new CriteriaRequestDto().filters(filter).page(0).limit(10);

      final ResponseEntity<ReservationPaginationResponse> response = ReservationControllerIT.this.restTemplate
          .exchange(MAPPING + SEARCH_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, criteria),
              ReservationPaginationResponse.class, criteria);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final ReservationPaginationResponse answer = response.getBody();
      Assertions.assertThat(answer).isNotNull();
      Assertions.assertThat(answer.getPagination()).usingRecursiveComparison()
          .isEqualTo(new Pagination().page(0).limit(10).total(1L));
      Assertions.assertThat(answer.getData()).usingRecursiveFieldByFieldElementComparator()
          .containsExactly(new ReservationDto().id(UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828"))
              .version(0)
              .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).roomTypeId(2)
              .guestId(UUID.fromString("f1a97f69-7fa0-4301-b498-128d78860828"))
              .start(LocalDate.of(2024, 5, 1)).end(LocalDate.of(2024, 5, 1)).status("ON"));
    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_reservations_exists_filter_with_sort_and_should_return_it() {
      final String filter = "id:'d7a97f69-7fa0-4301-b498-128d78860828'";
      final CriteriaRequestDto criteria = new CriteriaRequestDto().filters(filter).page(0).limit(10).sortBy("id")
          .sortDirection("ASC");

      final ResponseEntity<ReservationPaginationResponse> response = ReservationControllerIT.this.restTemplate
          .exchange(MAPPING + SEARCH_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, criteria),
              ReservationPaginationResponse.class, criteria);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final var answer = response.getBody();
      Assertions.assertThat(answer).as("reservations").isNotNull();
      Assertions.assertThat(answer.getPagination()).usingRecursiveComparison()
          .isEqualTo(new Pagination().page(0).limit(10).total(1L));
      Assertions.assertThat(answer.getData()).usingRecursiveFieldByFieldElementComparator()
          .containsExactly(new ReservationDto().id(UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828"))
              .version(0)
              .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).roomTypeId(2)
              .guestId(UUID.fromString("f1a97f69-7fa0-4301-b498-128d78860828"))
              .start(LocalDate.of(2024, 5, 1)).end(LocalDate.of(2024, 5, 1)).status("ON"));

    }

    @Test
    void when_reservations_not_exists_filter_with_sort_and_should_return_empty() {
      final String filter = "id:'11a97f69-7fa0-4301-b498-128d78860828'";
      final CriteriaRequestDto criteria = new CriteriaRequestDto().filters(filter).page(0).limit(10).sortBy("id")
          .sortDirection("ASC");

      final ResponseEntity<ReservationPaginationResponse> response = ReservationControllerIT.this.restTemplate
          .exchange(MAPPING + SEARCH_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, criteria),
              ReservationPaginationResponse.class, criteria);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final var answer = response.getBody();
      Assertions.assertThat(answer).as("reservations").isNotNull();
      Assertions.assertThat(answer.getPagination()).usingRecursiveComparison()
          .isEqualTo(new Pagination().page(0).limit(10).total(0L));
      Assertions.assertThat(answer.getData()).as("reservations").isEmpty();
    }
  }

  @Nested
  class SearchAudit {

    @Test
    void when_reservation_has_audit_return_it() {
      final UUID reservationId = UUID.randomUUID();
      final AuditFilters filters = AuditFilters.builder().id(reservationId).build();

      final int limit = 10;
      final ResponseEntity<ReservationListResponse> response = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + SEARCH_AUDIT_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, filters),
          ReservationListResponse.class, limit);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final ReservationListResponse answer = response.getBody();
      Assertions.assertThat(answer).as("reservations").isNotNull();
    }
  }

  @Nested
  class Create {

    @Test
    @Sql({"/sql/roomTypeInventory/single.sql"})
    void when_reservation_should_create_it() {
      final UUID reservationId = UUID.randomUUID();
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId)
          .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).roomTypeId(1)
          .guestId(UUID.randomUUID()).start(LocalDate.of(2024, 1, 30)).end(LocalDate.of(2024, 1, 30))
          .status("ON");

      final ResponseEntity<ReservationDto> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, RequestUtils.buildRequest(null, reservationDTO), ReservationDto.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);

      final ReservationDto answer = response.getBody();
      Assertions.assertThat(answer).usingRecursiveComparison().isEqualTo(reservationDTO);
      ReservationControllerIT.this.assertOutboxEvent(
          "reservation-out-0", "ReservationCreated", "Reservation", answer.getId().toString());
    }

    @Test
    void when_reservation_incorrect_data_should_not_create_it() {
      final UUID reservationId = UUID.randomUUID();
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId).hotelId(UUID.randomUUID())
          .roomTypeId(1).guestId(UUID.randomUUID()).start(LocalDate.now()).end(LocalDate.now().minusDays(2))
          .status("ON_1234567890_1234567890");

      final ResponseEntity<ProblemDetail> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, RequestUtils.buildRequest(null, reservationDTO), ProblemDetail.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

      final ProblemDetail answer = response.getBody();
      Assertions.assertThat(answer).as("problemDetail").isNotNull();
      Assertions.assertThat(answer.getDetail()).as("detail").isNotNull();
    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_reservation_already_exist_should_return_conflict() {
      final UUID reservationId = UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828");
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId).hotelId(UUID.randomUUID())
          .roomTypeId(1).guestId(UUID.randomUUID()).start(LocalDate.now()).end(LocalDate.now()).status("ON");

      final HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      headers.setAccept(Collections.singletonList(MediaType.APPLICATION_PROBLEM_JSON));

      final HttpEntity<?> request = new HttpEntity<>(reservationDTO, headers);

      final ResponseEntity<ProblemDetail> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, request, ProblemDetail.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_reservation_has_not_availability_should_return_conflict() {
      final UUID reservationId = UUID.fromString("d7b97f69-7fa0-4301-b498-128d78860828");
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId)
          .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).roomTypeId(1)
          .guestId(UUID.randomUUID()).start(LocalDate.of(2024, 1, 28)).end(LocalDate.of(2024, 1, 30))
          .status("ON");

      final HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      headers.setAccept(Collections.singletonList(MediaType.APPLICATION_PROBLEM_JSON));

      final HttpEntity<?> request = new HttpEntity<>(reservationDTO, headers);

      final ResponseEntity<ProblemDetail> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, request, ProblemDetail.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    }
  }

  @Nested
  class Update {

    @Test
    void when_reservation_not_exists_should_not_found_exception() {
      final UUID reservationId = UUID.randomUUID();
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId).hotelId(UUID.randomUUID())
          .roomTypeId(4).guestId(UUID.randomUUID()).start(LocalDate.now()).end(LocalDate.now()).status("ON");

      final ResponseEntity<ReservationDto> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, reservationDTO), ReservationDto.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    @Sql({"/sql/roomTypeInventory/single.sql"})
    void when_reservation_exists_should_update_it() {
      final UUID reservationId = UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828");
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId)
          .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).roomTypeId(1)
          .guestId(UUID.randomUUID()).start(LocalDate.of(2024, 1, 30)).end(LocalDate.of(2024, 1, 30))
          .status("ON");

      final ResponseEntity<ReservationDto> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, reservationDTO), ReservationDto.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final ReservationDto answer = response.getBody();
      Assertions.assertThat(answer).usingRecursiveComparison().isEqualTo(reservationDTO);
      ReservationControllerIT.this.assertOutboxEvent(
          "reservation-out-0", "ReservationUpdated", "Reservation", reservationId.toString());

      final ResponseEntity<ReservationDto> persisted = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null),
          ReservationDto.class, reservationId);
      Assertions.assertThat(persisted.getStatusCode()).isEqualTo(HttpStatus.OK);
      Assertions.assertThat(persisted.getBody()).usingRecursiveComparison().isEqualTo(new ReservationDto()
          .id(reservationId).version(1)
          .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828"))
          .roomTypeId(1).guestId(reservationDTO.getGuestId())
          .start(LocalDate.of(2024, 1, 30)).end(LocalDate.of(2024, 1, 30)).status("ON"));
    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_room_type_changes_on_same_dates_should_move_inventory() {
      final UUID hotelId = UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828");
      ReservationControllerIT.this.jdbcTemplate.update("""
          INSERT INTO public.room_type_inventory
            (id, "version", room_type_id, hotel_id, inventory_date, total_inventory, total_reserved)
          VALUES
            ('c2a97f69-7fa0-4301-b498-128d78860828', 0, 2, ?, '2024-05-01', 9, 1),
            ('c3a97f69-7fa0-4301-b498-128d78860828', 0, 1, ?, '2024-05-01', 5, 0)
          """, hotelId, hotelId);
      final UUID reservationId = UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828");
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId)
          .hotelId(hotelId).roomTypeId(1)
          .guestId(UUID.fromString("f1a97f69-7fa0-4301-b498-128d78860828"))
          .start(LocalDate.of(2024, 5, 1)).end(LocalDate.of(2024, 5, 1)).status("ON");

      final ResponseEntity<ReservationDto> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, reservationDTO), ReservationDto.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
      Assertions.assertThat(ReservationControllerIT.this.jdbcTemplate.queryForObject("""
          SELECT total_inventory * 100 + total_reserved
          FROM public.room_type_inventory
          WHERE hotel_id = ? AND room_type_id = 1 AND inventory_date = '2024-05-01'
          """, Long.class, hotelId)).isEqualTo(401L);
      Assertions.assertThat(ReservationControllerIT.this.jdbcTemplate.queryForObject("""
          SELECT total_inventory * 100 + total_reserved
          FROM public.room_type_inventory
          WHERE hotel_id = ? AND room_type_id = 2 AND inventory_date = '2024-05-01'
          """, Long.class, hotelId)).isEqualTo(1000L);
    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    @Sql({"/sql/roomTypeInventory/single.sql"})
    void when_updated_range_has_missing_inventory_day_should_keep_reservation_and_inventory() {
      final UUID reservationId = UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828");
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId)
          .hotelId(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).roomTypeId(1)
          .guestId(UUID.fromString("f1a97f69-7fa0-4301-b498-128d78860828"))
          .start(LocalDate.of(2024, 1, 30)).end(LocalDate.of(2024, 1, 31)).status("ON");

      final ResponseEntity<ProblemDetail> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, reservationDTO), ProblemDetail.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
      Assertions.assertThat(ReservationControllerIT.this.jdbcTemplate.queryForObject(
          "SELECT total_inventory * 100 + total_reserved FROM public.room_type_inventory WHERE id = ?",
          Integer.class, UUID.fromString("c1a97f69-7fa0-4301-b498-128d78860828"))).isEqualTo(1001);
      Assertions.assertThat(ReservationControllerIT.this.jdbcTemplate.queryForObject(
          "SELECT start_date FROM public.reservation WHERE id = ?", LocalDate.class, reservationId))
          .isEqualTo(LocalDate.of(2024, 5, 1));
    }

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_hotel_changes_should_return_conflict() {
      final UUID reservationId = UUID.fromString("d7a97f69-7fa0-4301-b498-128d78860828");
      final ReservationDto reservationDTO = new ReservationDto().id(reservationId)
          .hotelId(UUID.randomUUID()).roomTypeId(2)
          .guestId(UUID.fromString("f1a97f69-7fa0-4301-b498-128d78860828"))
          .start(LocalDate.of(2024, 5, 1)).end(LocalDate.of(2024, 5, 1)).status("ON");

      final ResponseEntity<ProblemDetail> response = ReservationControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, reservationDTO), ProblemDetail.class);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }
  }

  @Nested
  class Delete {

    @Test
    @Sql({"/sql/reservation/single.sql"})
    void when_reservation_exists_should_delete_it() {
      final String reservationId = "d7a97f69-7fa0-4301-b498-128d78860828";

      final ResponseEntity<Void> response = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + DELETE_PATH, HttpMethod.DELETE, RequestUtils.buildRequest(null, null), Void.class,
          reservationId);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
      ReservationControllerIT.this.assertOutboxEvent(
          "reservation-out-0", "ReservationDeleted", "Reservation", reservationId);
      final ResponseEntity<ReservationDto> deleted = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null),
          ReservationDto.class, reservationId);
      Assertions.assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void when_reservation_not_exists_and_delete_should_return_not_found() {
      final String reservationId = UUID.randomUUID().toString();

      final ResponseEntity<Void> response = ReservationControllerIT.this.restTemplate.exchange(
          MAPPING + DELETE_PATH, HttpMethod.DELETE, RequestUtils.buildRequest(null, null), Void.class,
          reservationId);

      Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  private void assertOutboxEvent(
      final String binding, final String eventType, final String entityType, final String aggregateId) {
    final List<String> headers = this.jdbcTemplate.queryForList(
        "select headers from scs_outbox where binding_name = ? and headers like ?",
        String.class, binding, "%" + eventType + "%");
    Assertions.assertThat(headers).hasSize(1);
    Assertions.assertThat(headers.getFirst()).contains(eventType, entityType, aggregateId,
        "event_id", "occurred_on", "schema_version");
    Assertions.assertThat(this.jdbcTemplate.queryForObject(
        "select count(*) from scs_outbox where binding_name = ? and headers like ? "
            + "and octet_length(payload) > 0",
        Integer.class, binding, "%" + eventType + "%")).isEqualTo(1);
  }

}
