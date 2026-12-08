package com.masters.domain.query;

public record AdministrativeDivisionFilter(
    String countryId, String code, String name, Integer divisionLevel, Boolean active) {
}
