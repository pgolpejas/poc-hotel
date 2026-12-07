package com.masters.domain.query;

public record CountryFilter(String isoAlpha2, String isoAlpha3, String name, Boolean active) {
}
