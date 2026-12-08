package com.poc.hotel.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.intuit.karate.Results;
import com.intuit.karate.Runner;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HotelReservationFlowIT {

  private static final Duration SERVICE_TIMEOUT = Duration.ofMinutes(2);
  private static final List<String> APPLICATION_MODULES = List.of("bc-masters", "bc-hotel", "bc-reservation");

  private final HttpClient httpClient = HttpClient.newHttpClient();
  private final List<Process> applicationProcesses = new ArrayList<>();

  private Path projectRoot;
  private Path logsDirectory;
  private String composeProject;
  private boolean composeStarted;

  @BeforeAll
  void startServices() throws Exception {
    this.projectRoot = Path.of(System.getProperty("poc.hotel.root")).toAbsolutePath().normalize();
    this.logsDirectory = this.projectRoot.resolve("e2e-tests/target/e2e-logs");
    this.composeProject = "poc-hotel-e2e-" + UUID.randomUUID().toString().substring(0, 8);
    Files.createDirectories(this.logsDirectory);

    try {
      this.composeStarted = true;
      this.runCompose("up", "--build", "--detach", "--wait", "--wait-timeout", "180");
      this.startApplication("bc-masters", 19082);
      this.awaitService("http://localhost:19082/actuator/health/readiness");
      final KafkaEventProbe kafka = KafkaEventProbe.start();
      final MasterDataApiSeeder.SeededMasterData masterData = MasterDataApiSeeder.create();
      assertThat(kafka.awaitEvent("poc.masters.country.v1", "ES", "CountryCreated").get("eventType"))
          .isEqualTo("CountryCreated");
      assertThat(kafka.awaitEvent("poc.masters.administrativeDivision.v1",
          masterData.divisionId(), "AdministrativeDivisionCreated").get("eventType"))
          .isEqualTo("AdministrativeDivisionCreated");
      assertThat(kafka.awaitEvent("poc.masters.municipality.v1",
          masterData.municipalityId(), "MunicipalityCreated").get("eventType"))
          .isEqualTo("MunicipalityCreated");
      this.startApplication("bc-hotel", 19080);
      this.startApplication("bc-reservation", 19081);
      this.awaitService("http://localhost:19080/actuator/health/readiness");
      this.awaitService("http://localhost:19081/actuator/health/readiness");
      this.awaitHotelMasterDataProjection();
      this.awaitReservationCountryProjection();
    } catch (final Exception failure) {
      this.stopServices(failure);
      throw failure;
    }
  }

  @AfterAll
  void stopServices() throws Exception {
    this.stopServices(null);
  }

  @Test
  void runsHotelReservationFlowFeature() {
    final Results results =
        Runner.path("classpath:com/poc/hotel/e2e/HotelReservationFlow.feature").parallel(1);
    assertThat(results.getFailCount()).as("Karate feature failures").isZero();
  }

  private void startApplication(final String module, final int port) throws IOException {
    final String mainClass = "bc-hotel".equals(module)
        ? "com.hotel.HotelApplication"
        : "bc-reservation".equals(module)
            ? "com.reservation.ReservationApplication"
            : "com.masters.MastersApplication";
    final Path logFile = this.logsDirectory.resolve(module + ".log");
    final List<String> command = new ArrayList<>(List.of(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-cp",
        this.runtimeClasspathFor(module),
        "-Dorg.apache.avro.SERIALIZABLE_PACKAGES=com.hotel.event.v1,com.room.event.v1,"
            + "com.reservation.event.v1,com.roomTypeInventory.event.v1,com.masters.event.v1",
        "-Dspring.docker.compose.enabled=false",
        "-Dserver.port=" + port,
        "-Dspring.datasource.url=" + this.databaseUrlFor(module),
        "-Dspring.datasource.jdbcUrl=" + this.databaseUrlFor(module),
        "-Dspring.cloud.stream.kafka.binder.brokers=localhost:29092",
        "-Dspring.cloud.stream.kafka.binder.defaultBrokerPort=29092",
        "-Dspring.cloud.stream.kafka.binder.producer-properties.schema.registry.url=http://localhost:18081",
        "-Dspring.cloud.stream.kafka.binder.consumer-properties.schema.registry.url=http://localhost:18081",
        "-Dspring.cloud.stream.schema-registry-client.endpoint=http://localhost:18081"));
    if ("bc-reservation".equals(module)) {
      command.add("-Dspring.data.redis.port=16379");
      command.add("-Dspring.mongodb.uri=mongodb://localhost:31011/admin?directConnection=true");
    }
    command.add(mainClass);
    final Process process = new ProcessBuilder(command)
        .directory(this.projectRoot.resolve(module).toFile())
        .redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.to(logFile.toFile()))
        .start();
    this.applicationProcesses.add(process);
  }

  private String databaseUrlFor(final String module) {
    return switch (module) {
      case "bc-masters" -> "jdbc:postgresql://localhost:5535/masters-db";
      case "bc-hotel" -> "jdbc:postgresql://localhost:5536/hotel-db";
      case "bc-reservation" -> "jdbc:postgresql://localhost:5537/reservation-db";
      default -> throw new IllegalArgumentException("Unknown application module: " + module);
    };
  }

  private String runtimeClasspathFor(final String module) {
    final String classpath = System.getProperty("surefire.test.class.path");
    assertThat(classpath).as("Failsafe test classpath").isNotBlank();
    final String pathSeparator = System.getProperty("path.separator");
    final String moduleClasses = this.projectRoot.resolve(module).resolve("target/classes").toString();
    final String dependencies = java.util.Arrays.stream(classpath.split(java.util.regex.Pattern.quote(pathSeparator)))
        .filter(entry -> APPLICATION_MODULES.stream()
            .noneMatch(application -> (entry.contains(application + "/target/classes")
                && !application.equals(module))
                || Path.of(entry).getFileName().toString().startsWith(application + "-")))
        .collect(java.util.stream.Collectors.joining(pathSeparator));
    return moduleClasses + pathSeparator + dependencies;
  }

  private void awaitService(final String healthUrl) {
    try {
      await().atMost(SERVICE_TIMEOUT).pollInterval(Duration.ofSeconds(1)).ignoreExceptions().untilAsserted(() -> {
        final var response = this.httpClient.send(java.net.http.HttpRequest.newBuilder()
            .uri(java.net.URI.create(healthUrl))
            .GET()
            .build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
      });
    } catch (final Exception failure) {
      throw new AssertionError("Service did not become healthy at " + healthUrl
          + "; inspect logs in " + this.logsDirectory, failure);
    }
  }

  private void awaitHotelMasterDataProjection() throws Exception {
    await().atMost(SERVICE_TIMEOUT).pollInterval(Duration.ofSeconds(1)).untilAsserted(() -> {
      try (var connection = DriverManager.getConnection(
          "jdbc:postgresql://localhost:5536/hotel-db", "admin", "admin");
          PreparedStatement statement = connection.prepareStatement("""
              SELECT
                (SELECT count(*) FROM master_country_projection WHERE id = 'ES' AND active)
                + (SELECT count(*) FROM master_administrative_division_projection
                   WHERE country_id = 'ES' AND code = 'MD' AND active)
                + (SELECT count(*) FROM master_municipality_projection municipality
                   JOIN master_administrative_division_projection division
                     ON division.id = municipality.administrative_division_id
                   WHERE division.country_id = 'ES' AND municipality.code = 'MAD'
                     AND municipality.active AND division.active)
              """)) {
        try (var result = statement.executeQuery()) {
          assertThat(result.next()).isTrue();
          assertThat(result.getInt(1)).isEqualTo(3);
        }
      }
    });
  }

  private void awaitReservationCountryProjection() throws Exception {
    final String date = LocalDate.now().toString();
    final String requestBody = """
        {
          "from": "%s",
          "to": "%s",
          "hotelCountries": ["ES"],
          "page": 0,
          "limit": 1,
          "sortDirection": "ASC",
          "sortBy": "start_date",
          "database": "MONGO"
        }
        """.formatted(date, date);
    await().atMost(SERVICE_TIMEOUT).pollInterval(Duration.ofSeconds(1)).untilAsserted(() -> {
      final HttpRequest request = HttpRequest.newBuilder()
          .uri(java.net.URI.create("http://localhost:19081/v1/informational/hotel-reservation/search"))
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(requestBody))
          .build();
      final HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());
      assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    });
  }

  private void runCompose(final String... arguments) throws Exception {
    final List<String> command = new ArrayList<>(List.of(
        "docker", "compose", "--project-name", this.composeProject,
        "--file", this.projectRoot.resolve("e2e-tests/compose.yaml").toString()));
    command.addAll(List.of(arguments));

    final Path logFile = this.logsDirectory.resolve("compose.log");
    final Process process = new ProcessBuilder(command)
        .directory(this.projectRoot.toFile())
        .redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile.toFile()))
        .start();
    if (!process.waitFor(4, TimeUnit.MINUTES)) {
      process.destroyForcibly();
      throw new IllegalStateException("Timed out running Docker Compose; inspect " + logFile);
    }
    if (process.exitValue() != 0) {
      throw new IllegalStateException("Docker Compose exited with code " + process.exitValue()
          + "; inspect " + logFile + System.lineSeparator() + Files.readString(logFile));
    }
  }

  private void stopServices(final Exception primaryFailure) throws Exception {
    Exception cleanupFailure = null;
    try {
      KafkaEventProbe.closeActive();
    } catch (final RuntimeException failure) {
      cleanupFailure = failure;
    }
    for (final Process process : this.applicationProcesses) {
      if (process.isAlive()) {
        process.destroy();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
          process.destroyForcibly();
          process.waitFor();
        }
      }
    }
    if (this.composeStarted) {
      try {
        this.runCompose("down", "--volumes", "--remove-orphans");
      } catch (final Exception failure) {
        if (cleanupFailure == null) {
          cleanupFailure = failure;
        } else {
          cleanupFailure.addSuppressed(failure);
        }
      }
    }
    if (cleanupFailure != null) {
      if (primaryFailure != null) {
        primaryFailure.addSuppressed(cleanupFailure);
      } else {
        throw cleanupFailure;
      }
    }
  }
}
