package com.masters.infrastructure.controller;

import java.util.UUID;

public record MunicipalityResponse(
    UUID id, UUID administrativeDivisionId, String code, String name, boolean active, int version) {
}
