package com.hotel.infrastructure.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import com.hotel.core.infrastructure.database.audit.AuditFilters;
import com.hotel.openapi.model.CriteriaRequestDto;
import com.hotel.openapi.model.HotelDto;
import com.hotel.openapi.model.HotelListResponse;
import com.hotel.openapi.model.HotelPaginationResponse;
import com.hotel.openapi.model.Pagination;
import com.hotel.utils.BaseITTest;
import com.hotel.utils.MasterDataFixtures;
import com.hotel.utils.RequestUtils;
import org.junit.jupiter.api.BeforeEach;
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
class HotelControllerIT extends BaseITTest {

  private static final String DELIMITER_PATH = "/";

  private static final String MAPPING = DELIMITER_PATH + "v1/hotel";

  private static final String FIND_BY_ID_PATH = DELIMITER_PATH + "{id}";

  private static final String DELETE_PATH = DELIMITER_PATH + "{id}";

  private static final String SEARCH_PATH = DELIMITER_PATH + "search";

  private static final String SEARCH_AUDIT_PATH = DELIMITER_PATH + "search-audit/{limit}";

  @Autowired
  protected TestRestTemplate restTemplate;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void seedMasterData() {
    MasterDataFixtures.seed(this.jdbcTemplate);
  }

  @Nested
  class FindById {

    @Test
    @Sql({"/sql/hotel/single.sql"})
    void when_hotel_exists_should_return_it() {
      final String hotelId = "a1a97f69-7fa0-4301-b498-128d78860828";

      final ResponseEntity<HotelDto> response = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null), HotelDto.class,
          hotelId);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final HotelDto answer = response.getBody();
      assertThat(answer).usingRecursiveComparison().isEqualTo(new HotelDto()
          .id(UUID.fromString(hotelId)).version(0).name("HOTEL_1").address("ADDRESS_1").city("CITY_1")
          .state("STATE_1").country("COUNTRY_1").postalCode("56789"));
    }

    @Test
    void when_hotel_not_exists_should_return_not_found() {
      final String hotelId = UUID.randomUUID().toString();

      final ResponseEntity<HotelDto> response = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null), HotelDto.class,
          hotelId);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  @Nested
  class Search {

    @Test
    @Sql({"/sql/hotel/single.sql"})
    void when_hotels_exists_filter_and_should_return_it() {
      final String filter = "id:'a1a97f69-7fa0-4301-b498-128d78860828'";
      final CriteriaRequestDto criteria = new CriteriaRequestDto().filters(filter).page(0).limit(10);

      final ResponseEntity<HotelPaginationResponse> response = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + SEARCH_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, criteria),
          HotelPaginationResponse.class, criteria);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final HotelPaginationResponse answer = response.getBody();
      assertThat(answer).isNotNull();
      assertThat(answer.getPagination()).usingRecursiveComparison()
          .isEqualTo(new Pagination().page(0).limit(10).total(1L));
      assertThat(answer.getData()).usingRecursiveFieldByFieldElementComparator()
          .containsExactly(new HotelDto().id(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).version(0)
              .name("HOTEL_1").address("ADDRESS_1").city("CITY_1").state("STATE_1")
              .country("COUNTRY_1").postalCode("56789"));
    }

    @Test
    @Sql({"/sql/hotel/single.sql"})
    void when_hotels_exists_filter_with_sort_and_should_return_it() {
      final String filter = "id:'a1a97f69-7fa0-4301-b498-128d78860828'";
      final CriteriaRequestDto criteria = new CriteriaRequestDto().filters(filter).page(0).limit(10).sortBy("id")
          .sortDirection("ASC");

      final ResponseEntity<HotelPaginationResponse> response = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + SEARCH_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, criteria),
          HotelPaginationResponse.class, criteria);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final var answer = response.getBody();
      assertThat(answer).as("hotels").isNotNull();
      assertThat(answer.getPagination()).usingRecursiveComparison()
          .isEqualTo(new Pagination().page(0).limit(10).total(1L));
      assertThat(answer.getData()).usingRecursiveFieldByFieldElementComparator()
          .containsExactly(new HotelDto().id(UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828")).version(0)
              .name("HOTEL_1").address("ADDRESS_1").city("CITY_1").state("STATE_1")
              .country("COUNTRY_1").postalCode("56789"));

    }

    @Test
    void when_hotels_not_exists_filter_with_sort_and_should_return_empty() {
      final String filter = "id:'11a97f69-7fa0-4301-b498-128d78860828'";
      final CriteriaRequestDto criteria = new CriteriaRequestDto().filters(filter).page(0).limit(10).sortBy("id")
          .sortDirection("ASC");

      final ResponseEntity<HotelPaginationResponse> response = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + SEARCH_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, criteria),
          HotelPaginationResponse.class, criteria);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final var answer = response.getBody();
      assertThat(answer).as("hotels").isNotNull();
      assertThat(answer.getPagination()).usingRecursiveComparison()
          .isEqualTo(new Pagination().page(0).limit(10).total(0L));
      assertThat(answer.getData()).as("hotels").isEmpty();
    }
  }

  @Nested
  class SearchAudit {

    @Test
    void when_hotel_has_audit_return_it() {
      final UUID hotelId = UUID.randomUUID();
      final AuditFilters filters = AuditFilters.builder().id(hotelId).build();

      final int limit = 10;
      final ResponseEntity<HotelListResponse> response = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + SEARCH_AUDIT_PATH, HttpMethod.POST, RequestUtils.buildRequest(null, filters),
          HotelListResponse.class, limit);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final HotelListResponse answer = response.getBody();
      assertThat(answer).as("hotels").isNotNull();
    }
  }

  @Nested
  class Create {

    @Test
    void when_hotel_should_create_it() {
      final UUID hotelId = UUID.randomUUID();
      final HotelDto hotelDTO = new HotelDto().id(hotelId).name("Hotel").address("Address")

          .city("Madrid").state("MD").country("ES").postalCode("12345");

      final ResponseEntity<HotelDto> response = HotelControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, RequestUtils.buildRequest(null, hotelDTO), HotelDto.class);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);

      final HotelDto answer = response.getBody();
      assertThat(answer).usingRecursiveComparison().isEqualTo(hotelDTO);

      HotelControllerIT.this.assertOutboxEvent(
          "hotel-out-0", "HotelCreated", "Hotel", answer.getId().toString());
    }

    @Test
    void when_hotel_incorrect_data_should_not_create_it() {
      final UUID hotelId = UUID.randomUUID();
      final HotelDto hotelDTO = new HotelDto().id(hotelId).name("Hotel").address("Address")

          .city("Madrid").state("MD").country("ES").postalCode("123452423424234");

      final ResponseEntity<ProblemDetail> response = HotelControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, RequestUtils.buildRequest(null, hotelDTO), ProblemDetail.class);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

      final ProblemDetail answer = response.getBody();
      assertThat(answer).as("problemDetail").isNotNull();
      assertThat(answer.getDetail()).as("detail").isNotNull();
    }

    @Test
    void when_hotel_references_unknown_administrative_division_should_return_bad_request() {
      final HotelDto hotelDTO = new HotelDto().id(UUID.randomUUID()).name("Hotel").address("Address")
          .city("Madrid").state("Unknown").country("ES").postalCode("12345");

      final ResponseEntity<ProblemDetail> response = HotelControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, RequestUtils.buildRequest(null, hotelDTO), ProblemDetail.class);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      assertThat(response.getBody()).isNotNull();
      assertThat(response.getBody().getDetail()).contains("state");
    }

    @Test
    @Sql({"/sql/hotel/single.sql"})
    void when_hotel_already_exist_should_return_conflict() {
      final UUID hotelId = UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828");
      final HotelDto hotelDTO = new HotelDto().id(hotelId).name("Hotel").address("Address")

          .city("Madrid").state("MD").country("ES").postalCode("12345");

      final HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      headers.setAccept(Collections.singletonList(MediaType.APPLICATION_PROBLEM_JSON));

      final HttpEntity<?> request = new HttpEntity<>(hotelDTO, headers);

      final ResponseEntity<ProblemDetail> response = HotelControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.POST, request, ProblemDetail.class);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    }

  }

  @Nested
  class Update {

    @Test
    void when_hotel_not_exists_should_not_found_exception() {
      final UUID hotelId = UUID.randomUUID();
      final HotelDto hotelDTO = new HotelDto().id(hotelId).name("Hotel").address("Address").city("Madrid")
          .state("MD").country("ES").postalCode("12345");

      final ResponseEntity<HotelDto> response = HotelControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, hotelDTO), HotelDto.class);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Sql({"/sql/hotel/single.sql"})
    void when_hotel_exists_should_update_it() {
      final UUID hotelId = UUID.fromString("a1a97f69-7fa0-4301-b498-128d78860828");
      final HotelDto hotelDTO = new HotelDto().id(hotelId).name("Hotel").address("Address")

          .city("Madrid").state("MD").country("ES").postalCode("12345");

      final ResponseEntity<HotelDto> response = HotelControllerIT.this.restTemplate.exchange(MAPPING,
          HttpMethod.PUT, RequestUtils.buildRequest(null, hotelDTO), HotelDto.class);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

      final HotelDto answer = response.getBody();
      assertThat(answer).usingRecursiveComparison().isEqualTo(hotelDTO);
      HotelControllerIT.this.assertOutboxEvent("hotel-out-0", "HotelUpdated", "Hotel", hotelId.toString());

      final ResponseEntity<HotelDto> persisted = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null), HotelDto.class,
          hotelId);
      assertThat(persisted.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(persisted.getBody()).usingRecursiveComparison().isEqualTo(new HotelDto()
          .id(hotelId).version(1).name("Hotel").address("Address").city("Madrid")
          .state("MD").country("ES").postalCode("12345"));
    }
  }

  @Nested
  class Delete {

    @Test
    @Sql({"/sql/hotel/single.sql"})
    void when_hotel_exists_should_delete_it() {
      final String hotelId = "a1a97f69-7fa0-4301-b498-128d78860828";

      final ResponseEntity<Void> response = HotelControllerIT.this.restTemplate.exchange(MAPPING + DELETE_PATH,
          HttpMethod.DELETE, RequestUtils.buildRequest(null, null), Void.class, hotelId);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
      HotelControllerIT.this.assertOutboxEvent("hotel-out-0", "HotelDeleted", "Hotel", hotelId);
      final ResponseEntity<HotelDto> deleted = HotelControllerIT.this.restTemplate.exchange(
          MAPPING + FIND_BY_ID_PATH, HttpMethod.GET, RequestUtils.buildRequest(null, null), HotelDto.class,
          hotelId);
      assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void when_hotel_not_exists_and_delete_should_return_not_found() {
      final String hotelId = UUID.randomUUID().toString();

      final ResponseEntity<Void> response = HotelControllerIT.this.restTemplate.exchange(MAPPING + DELETE_PATH,
          HttpMethod.DELETE, RequestUtils.buildRequest(null, null), Void.class, hotelId);

      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  private void assertOutboxEvent(
      final String binding, final String eventType, final String entityType, final String aggregateId) {
    final List<String> headers = this.jdbcTemplate.queryForList(
        "select headers from scs_outbox where binding_name = ? and headers like ?",
        String.class, binding, "%" + eventType + "%");
    assertThat(headers).hasSize(1);
    assertThat(headers.getFirst()).contains(eventType, entityType, aggregateId,
        "event_id", "occurred_on", "schema_version");
    assertThat(this.jdbcTemplate.queryForObject(
        "select count(*) from scs_outbox where binding_name = ? and headers like ? "
            + "and octet_length(payload) > 0",
        Integer.class, binding, "%" + eventType + "%")).isEqualTo(1);
  }

}
