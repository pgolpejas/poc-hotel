package com.reservation.infrastructure.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.reservation.utils.BaseITTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Guards the OpenAPI documentation surface through the springdoc 2.x to 3.x
 * upgrade (Spring Boot 4 migration step). Assert on the OpenAPI contract,
 * not on springdoc internals.
 */
@AutoConfigureTestRestTemplate
class ReservationApiDocsIT extends BaseITTest {

  @Nested
  @DisplayName("when querying the openapi documentation")
  class WhenQueryingOpenApiDocs {

    @Autowired
    private TestRestTemplate testRestTemplate;

    @Test
    void when_v3_api_docs_expect_valid_openapi_document() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/v3/api-docs", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(response.getBody()).isNotNull();
      assertThat(response.getBody()).contains("\"openapi\"");
    }

    @Test
    void when_swaggerui_redirect_expect_ok() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/swagger-ui/index.html", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
  }
}
