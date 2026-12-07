package com.poc.hotel.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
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
      this.startApplication("bc-hotel", 9080);
      this.startApplication("bc-reservation", 9081);
      this.awaitService("http://localhost:9080/actuator/health/readiness");
      this.awaitService("http://localhost:9081/actuator/health/readiness");
      KafkaEventProbe.start();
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
        : "com.reservation.ReservationApplication";
    final Path logFile = this.logsDirectory.resolve(module + ".log");
    final Process process = new ProcessBuilder(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-cp",
        this.runtimeClasspathFor(module),
        "-Dorg.apache.avro.SERIALIZABLE_PACKAGES=com.hotel.event.v1,com.room.event.v1,"
            + "com.reservation.event.v1,com.roomTypeInventory.event.v1,com.masters.event.v1",
        "-Dspring.docker.compose.enabled=false",
        "-Dserver.port=" + port,
        mainClass)
        .directory(this.projectRoot.resolve(module).toFile())
        .redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.to(logFile.toFile()))
        .start();
    this.applicationProcesses.add(process);
  }

  private String runtimeClasspathFor(final String module) {
    final String classpath = System.getProperty("surefire.test.class.path");
    assertThat(classpath).as("Failsafe test classpath").isNotBlank();
    final String otherApplication = "bc-hotel".equals(module) ? "bc-reservation" : "bc-hotel";
    final String pathSeparator = System.getProperty("path.separator");
    return java.util.Arrays.stream(classpath.split(java.util.regex.Pattern.quote(pathSeparator)))
        .filter(entry -> !entry.contains(otherApplication + "/target/classes"))
        .filter(entry -> !Path.of(entry).getFileName().toString().startsWith(otherApplication + "-"))
        .collect(java.util.stream.Collectors.joining(pathSeparator));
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
