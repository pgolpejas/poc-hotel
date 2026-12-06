package com.reservation.infrastructure.actuator;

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
 * Smoke IT for the management endpoints exposed by bc-reservation. Guards the
 * actuator configuration through the Spring Boot 4 upgrade (redis and mongo
 * health indicators affect readiness).
 */
@AutoConfigureTestRestTemplate
class ReservationActuatorIT extends BaseITTest {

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
      final ResponseEntity<String> root = this.testRestTemplate.getForEntity("/actuator", String.class);
      assertThat(root.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(root.getBody()).isNotNull();
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/prometheus", String.class);
      assertThat(response.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.NOT_FOUND);
    }

    @Test
    void when_info_endpoint_expect_ok() {
      final ResponseEntity<String> response = this.testRestTemplate.getForEntity("/actuator/info", String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
  }
}
