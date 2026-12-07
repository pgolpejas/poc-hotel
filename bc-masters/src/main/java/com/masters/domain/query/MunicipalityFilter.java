package com.masters.domain.query;

import java.util.UUID;

public record MunicipalityFilter(
    UUID administrativeDivisionId, String code, String name, Boolean active) {
}
