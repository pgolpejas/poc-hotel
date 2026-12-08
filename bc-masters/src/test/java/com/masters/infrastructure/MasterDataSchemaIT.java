package com.masters.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.repository.CountryStore;
import com.masters.openapi.model.AdministrativeDivisionPageResponse;
import com.masters.openapi.model.AdministrativeDivisionResponse;
import com.masters.openapi.model.CountryPageResponse;
import com.masters.openapi.model.CountryResponse;
import com.masters.openapi.model.CreateAdministrativeDivisionRequest;
import com.masters.openapi.model.CreateCountryRequest;
import com.masters.openapi.model.CreateMunicipalityRequest;
import com.masters.openapi.model.MunicipalityPageResponse;
import com.masters.openapi.model.MunicipalityResponse;
import com.masters.openapi.model.ResourceIdResponse;
import com.masters.openapi.model.UpdateAdministrativeDivisionRequest;
import com.masters.openapi.model.UpdateCountryRequest;
import com.masters.openapi.model.UpdateMunicipalityRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.cloud.stream.binder.test.EnableTestBinder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@EnableTestBinder
@Testcontainers
class MasterDataSchemaIT {

  @Container
  private static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>("postgres:17.4")
          .withDatabaseName("masters_db")
          .withUsername("test")
          .withPassword("test");

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private CountryStore countryStore;

  @Autowired
  private TestRestTemplate restTemplate;

  @BeforeEach
  void cleanDatabase() {
    this.jdbcTemplate.update("delete from municipality");
    this.jdbcTemplate.update("delete from administrative_division");
    this.jdbcTemplate.update("delete from country");
    this.jdbcTemplate.update("delete from scs_outbox");
  }

  @DynamicPropertySource
  static void databaseProperties(final DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.cloud.stream.default-binder", () -> "test");
    registry.add("scs-outbox.publishing.scheduler.fixed-rate", () -> "60000");
  }

  @Test
  void liquibaseCreatesTheGeographyMasterTables() {
    assertThat(tableExists("country")).isTrue();
    assertThat(tableExists("administrative_division")).isTrue();
    assertThat(tableExists("municipality")).isTrue();
    assertThat(tableExists("scs_outbox")).isTrue();
    assertThat(tableExists("shedlock")).isTrue();
  }

  @Test
  void springDataJdbcPersistsAggregateVersionsAndRejectsStaleUpdates() {
    final Instant now = Instant.parse("2026-12-07T10:15:30Z");
    final Country original = this.countryStore.save(
        Country.create(new CountryId("ZZ"), "ZZZ", "Testland", true, now, "service:bc-masters"));
    assertThat(original.version()).isZero();

    final Country current = original.update("ZZZ", "Current name", true, now.plusSeconds(1),
        "service:bc-masters").orElseThrow();
    final Country saved = this.countryStore.save(current);
    assertThat(saved.version()).isEqualTo(1);

    final Country stale = original.update("ZZZ", "Stale name", true, now.plusSeconds(2),
        "service:bc-masters").orElseThrow();
    assertThatThrownBy(() -> this.countryStore.save(stale))
        .isInstanceOf(OptimisticLockingFailureException.class);
  }

  @Test
  void openApiDocsExposeGeneratedMasterDataEndpoints() {
    final ResponseEntity<String> response = this.restTemplate.getForEntity("/v3/api-docs", String.class);

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(response.getBody()).contains(
        "\"/api/v1/countries\"",
        "\"/api/v1/administrative-divisions\"",
        "\"/api/v1/municipalities\"");
  }

  @Test
  void countryEndpointsPersistDataAndCaptureEachWriteEvent() {
    final ResponseEntity<ResourceIdResponse> createdCountry = this.exchange(
        "/api/v1/countries", HttpMethod.POST,
        new CreateCountryRequest("ES", "ESP", "Spain", true), ResourceIdResponse.class);
    assertThat(createdCountry.getStatusCode().value()).isEqualTo(201);
    assertThat(createdCountry.getBody()).isEqualTo(new ResourceIdResponse("ES"));
    this.assertOutboxEvent("country-out-0", "CountryCreated", "Country", "ES");
    final int eventsAfterCountryCreate = this.outboxCount();

    final ResponseEntity<CountryResponse> country =
        this.exchange("/api/v1/countries/ES", HttpMethod.GET, null, CountryResponse.class);
    assertThat(country.getStatusCode().value()).isEqualTo(200);
    assertThat(country.getBody()).isEqualTo(new CountryResponse("ES", "ESP", "Spain", true, 0));
    final ResponseEntity<CountryPageResponse> countryPage = this.restTemplate.exchange(
        "/api/v1/countries?name=spai&active=true&page=0&size=10&sortBy=name&direction=ASC",
        HttpMethod.GET, null, new ParameterizedTypeReference<>() {
        });
    assertThat(countryPage.getStatusCode().value()).isEqualTo(200);
    assertThat(countryPage.getBody().getData())
        .containsExactly(new CountryResponse("ES", "ESP", "Spain", true, 0));
    assertThat(this.outboxCount()).isEqualTo(eventsAfterCountryCreate);

    final ResponseEntity<ResourceIdResponse> updatedCountry = this.exchange("/api/v1/countries/ES", HttpMethod.PUT,
        new UpdateCountryRequest("ESP", "España", false), ResourceIdResponse.class);
    assertThat(updatedCountry.getStatusCode().value()).isEqualTo(200);
    assertThat(updatedCountry.getBody()).isEqualTo(new ResourceIdResponse("ES"));
    this.assertOutboxEvent("country-out-0", "CountryUpdated", "Country", "ES");
    final ResponseEntity<CountryResponse> updatedCountryRead =
        this.exchange("/api/v1/countries/ES", HttpMethod.GET, null, CountryResponse.class);
    assertThat(updatedCountryRead.getStatusCode().value()).isEqualTo(200);
    assertThat(updatedCountryRead.getBody()).isEqualTo(new CountryResponse("ES", "ESP", "España", false, 1));
    final ResponseEntity<Void> deletedCountry = this.exchange(
        "/api/v1/countries/ES", HttpMethod.DELETE, null, Void.class);
    assertThat(deletedCountry.getStatusCode().value()).isEqualTo(204);
    this.assertOutboxEvent("country-out-0", "CountryDeleted", "Country", "ES");
    assertThat(this.jdbcTemplate.queryForObject("select count(*) from country", Integer.class)).isZero();
  }

  @Test
  void administrativeDivisionEndpointsPersistDataAndCaptureEachWriteEvent() {
    this.createCountry();
    final UUID divisionId = this.createDivision();
    this.assertOutboxEvent("administrative-division-out-0",
        "AdministrativeDivisionCreated", "AdministrativeDivision", divisionId.toString());
    final ResponseEntity<AdministrativeDivisionResponse> division = this.exchange(
        "/api/v1/administrative-divisions/" + divisionId, HttpMethod.GET, null,
        AdministrativeDivisionResponse.class);
    assertThat(division.getStatusCode().value()).isEqualTo(200);
    assertThat(division.getBody()).isEqualTo(
        new AdministrativeDivisionResponse(divisionId, "ES", "MAD", "Madrid", 1, true, 0));
    final ResponseEntity<AdministrativeDivisionPageResponse> divisionPage = this.restTemplate.exchange(
        "/api/v1/administrative-divisions?countryId=ES&name=mad&divisionLevel=1&active=true"
            + "&page=0&size=10&sortBy=name&direction=ASC",
        HttpMethod.GET, null, new ParameterizedTypeReference<>() {
        });
    assertThat(divisionPage.getStatusCode().value()).isEqualTo(200);
    assertThat(divisionPage.getBody().getData())
        .containsExactly(new AdministrativeDivisionResponse(divisionId, "ES", "MAD", "Madrid", 1, true, 0));

    final ResponseEntity<ResourceIdResponse> updatedDivision = this.exchange(
        "/api/v1/administrative-divisions/" + divisionId, HttpMethod.PUT,
        new UpdateAdministrativeDivisionRequest("MAD", "Comunidad de Madrid", 1, false),
        ResourceIdResponse.class);
    assertThat(updatedDivision.getStatusCode().value()).isEqualTo(200);
    assertThat(updatedDivision.getBody()).isEqualTo(new ResourceIdResponse(divisionId.toString()));
    this.assertOutboxEvent("administrative-division-out-0",
        "AdministrativeDivisionUpdated", "AdministrativeDivision", divisionId.toString());
    final ResponseEntity<AdministrativeDivisionResponse> updatedDivisionRead = this.exchange(
        "/api/v1/administrative-divisions/" + divisionId, HttpMethod.GET, null,
        AdministrativeDivisionResponse.class);
    assertThat(updatedDivisionRead.getStatusCode().value()).isEqualTo(200);
    assertThat(updatedDivisionRead.getBody()).isEqualTo(new AdministrativeDivisionResponse(
        divisionId, "ES", "MAD", "Comunidad de Madrid", 1, false, 1));
    final ResponseEntity<Void> deletedDivision = this.exchange(
        "/api/v1/administrative-divisions/" + divisionId, HttpMethod.DELETE, null, Void.class);
    assertThat(deletedDivision.getStatusCode().value()).isEqualTo(204);
    this.assertOutboxEvent("administrative-division-out-0",
        "AdministrativeDivisionDeleted", "AdministrativeDivision", divisionId.toString());
    assertThat(this.jdbcTemplate.queryForObject(
        "select count(*) from administrative_division", Integer.class)).isZero();
  }

  @Test
  void municipalityEndpointsPersistDataAndCaptureEachWriteEvent() {
    this.createCountry();
    final UUID divisionId = this.createDivision();
    this.assertOutboxEvent("administrative-division-out-0",
        "AdministrativeDivisionCreated", "AdministrativeDivision", divisionId.toString());
    final UUID municipalityId = this.createMunicipality(divisionId);
    this.assertOutboxEvent("municipality-out-0", "MunicipalityCreated", "Municipality",
        municipalityId.toString());
    final ResponseEntity<MunicipalityResponse> municipality = this.exchange(
        "/api/v1/municipalities/" + municipalityId, HttpMethod.GET, null, MunicipalityResponse.class);
    assertThat(municipality.getStatusCode().value()).isEqualTo(200);
    assertThat(municipality.getBody()).isEqualTo(
        new MunicipalityResponse(municipalityId, divisionId, "MAD", "Madrid", true, 0));
    final ResponseEntity<MunicipalityPageResponse> municipalityPage = this.restTemplate.exchange(
        "/api/v1/municipalities?administrativeDivisionId=" + divisionId
            + "&code=mad&active=true&page=0&size=10&sortBy=name&direction=ASC",
        HttpMethod.GET, null, new ParameterizedTypeReference<>() {
        });
    assertThat(municipalityPage.getStatusCode().value()).isEqualTo(200);
    assertThat(municipalityPage.getBody().getData())
        .containsExactly(new MunicipalityResponse(municipalityId, divisionId, "MAD", "Madrid", true, 0));

    final ResponseEntity<ResourceIdResponse> updatedMunicipality = this.exchange(
        "/api/v1/municipalities/" + municipalityId, HttpMethod.PUT,
        new UpdateMunicipalityRequest("MAD", "Madrid capital", false), ResourceIdResponse.class);
    assertThat(updatedMunicipality.getStatusCode().value()).isEqualTo(200);
    assertThat(updatedMunicipality.getBody()).isEqualTo(new ResourceIdResponse(municipalityId.toString()));
    this.assertOutboxEvent("municipality-out-0", "MunicipalityUpdated", "Municipality",
        municipalityId.toString());
    final ResponseEntity<MunicipalityResponse> updatedMunicipalityRead = this.exchange(
        "/api/v1/municipalities/" + municipalityId, HttpMethod.GET, null, MunicipalityResponse.class);
    assertThat(updatedMunicipalityRead.getStatusCode().value()).isEqualTo(200);
    assertThat(updatedMunicipalityRead.getBody()).isEqualTo(
        new MunicipalityResponse(municipalityId, divisionId, "MAD", "Madrid capital", false, 1));
    final ResponseEntity<Void> deletedMunicipality = this.exchange(
        "/api/v1/municipalities/" + municipalityId, HttpMethod.DELETE, null, Void.class);
    assertThat(deletedMunicipality.getStatusCode().value()).isEqualTo(204);
    this.assertOutboxEvent("municipality-out-0", "MunicipalityDeleted", "Municipality",
        municipalityId.toString());
    assertThat(this.jdbcTemplate.queryForObject("select count(*) from municipality", Integer.class)).isZero();
  }

  private void createCountry() {
    final ResponseEntity<ResourceIdResponse> response = this.exchange(
        "/api/v1/countries", HttpMethod.POST,
        new CreateCountryRequest("ES", "ESP", "Spain", true), ResourceIdResponse.class);
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getBody()).isEqualTo(new ResourceIdResponse("ES"));
  }

  private UUID createDivision() {
    final ResponseEntity<ResourceIdResponse> response = this.exchange(
        "/api/v1/administrative-divisions", HttpMethod.POST,
        new CreateAdministrativeDivisionRequest("ES", "MAD", "Madrid", 1, true),
        ResourceIdResponse.class);
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getBody()).isNotNull();
    return UUID.fromString(response.getBody().getId());
  }

  private UUID createMunicipality(final UUID divisionId) {
    final ResponseEntity<ResourceIdResponse> response = this.exchange(
        "/api/v1/municipalities", HttpMethod.POST,
        new CreateMunicipalityRequest(divisionId, "MAD", "Madrid", true), ResourceIdResponse.class);
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getBody()).isNotNull();
    return UUID.fromString(response.getBody().getId());
  }

  private <T> ResponseEntity<T> exchange(
      final String path, final HttpMethod method, final Object body, final Class<T> responseType) {
    final HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return this.restTemplate.exchange(path, method, new HttpEntity<>(body, headers), responseType);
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

  private int outboxCount() {
    return this.jdbcTemplate.queryForObject("select count(*) from scs_outbox", Integer.class);
  }

  private boolean tableExists(final String tableName) {
    return Boolean.TRUE.equals(this.jdbcTemplate.queryForObject(
        "select exists (select 1 from information_schema.tables "
            + "where table_schema = 'public' and table_name = ?)",
        Boolean.class, tableName));
  }
}
