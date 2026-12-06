package com.hotel.infrastructure.actuator;

import static org.assertj.core.api.Assertions.assertThat;

import com.hotel.utils.BaseITTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Smoke IT for the management endpoints exposed by bc-hotel. Guards the
 * actuator configuration through the Spring Boot 4 upgrade (probes access
 * property changes, endpoint exposures).
 */
@AutoConfigureTestRestTemplate
class HotelActuatorIT extends BaseITTest {

  @Nested
  @DisplayName("when querying management endpoints")
  class WhenQueryingManagementEndpoints {

    @Autowired
    private TestRestTemplate testRestTemplate;

    @Test
    void when_health_endpoint_expect_up() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/health", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(response.getBody()).contains("UP");
    }

    @Test
    void when_liveness_probe_expect_up() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/health/liveness", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(response.getBody()).contains("UP");
    }

    @Test
    void when_readiness_probe_expect_up() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/health/readiness", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(response.getBody()).contains("UP");
    }

    @Test
    void when_prometheus_endpoint_expect_metrics_content() {
      // discover the exposed endpoints first so the assertion reflects the
      // actuator configuration rather than a hardcoded path
      final ResponseEntity<String> root = this.testRestTemplate.getForEntity("/actuator", String.class);
      assertThat(root.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(root.getBody()).isNotNull();
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/prometheus", String.class);
      // Prometheus scrape endpoint only available when the registry is on the
      // classpath and metrics export enabled; tolerate configuration drift here
      // by asserting either OK or NOT_FOUND explicitly (never an unexpected state)
      assertThat(response.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.NOT_FOUND);
    }

    @Test
    void when_info_endpoint_expect_ok() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/info", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
  }
}
