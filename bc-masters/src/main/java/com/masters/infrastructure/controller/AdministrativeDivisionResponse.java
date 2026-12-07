package com.masters.infrastructure.controller;

import java.util.UUID;

public record AdministrativeDivisionResponse(
    UUID id, String countryId, String code, String name, int divisionLevel, boolean active, int version) {
}
