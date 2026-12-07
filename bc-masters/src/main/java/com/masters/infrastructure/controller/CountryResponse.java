package com.masters.infrastructure.controller;

public record CountryResponse(
    String isoAlpha2, String isoAlpha3, String name, boolean active, int version) {
}
