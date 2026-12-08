package com.masters.application.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateCountryCommand(
    @NotBlank @Pattern(regexp = "[A-Z]{3}") String isoAlpha3,
    @NotBlank @Size(max = 150) String name,
    @NotNull Boolean active) {
}
