package com.poc.hotel.e2e;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

final class MasterDataApiSeeder {

  private static final String BASE_URL = "http://localhost:19082/api/v1";
  private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private MasterDataApiSeeder() {
  }

  static SeededMasterData create() throws IOException, InterruptedException {
    post("/countries", Map.of(
        "isoAlpha2", "ES",
        "isoAlpha3", "ESP",
        "name", "Spain",
        "active", true));
    final String divisionId = post("/administrative-divisions", Map.of(
        "countryId", "ES",
        "code", "MD",
        "name", "Madrid",
        "divisionLevel", 1,
        "active", true));
    final String municipalityId = post("/municipalities", Map.of(
        "administrativeDivisionId", divisionId,
        "code", "MAD",
        "name", "Madrid",
        "active", true));

    return new SeededMasterData(divisionId, municipalityId);
  }

  private static String post(final String path, final Map<String, Object> body)
      throws IOException, InterruptedException {
    final HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(BASE_URL + path))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(OBJECT_MAPPER.writeValueAsString(body)))
        .build();
    final HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() != 201) {
      throw new IllegalStateException("Master-data request " + path + " returned "
          + response.statusCode() + ": " + response.body());
    }

    final JsonNode resourceId = OBJECT_MAPPER.readTree(response.body()).path("id");
    if (resourceId.isMissingNode() || resourceId.asText().isBlank()) {
      throw new IllegalStateException("Master-data request " + path + " returned no resource id");
    }
    return resourceId.asText();
  }

  record SeededMasterData(String divisionId, String municipalityId) {
  }
}
