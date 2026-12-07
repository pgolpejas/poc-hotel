package com.masters.application.command;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAdministrativeDivisionCommand(
    @NotBlank @Pattern(regexp = "[A-Z]{2}") String countryId,
    @NotBlank @Size(max = 32) String code,
    @NotBlank @Size(max = 150) String name,
    @Min(1) int divisionLevel,
    @NotNull Boolean active) {
}
