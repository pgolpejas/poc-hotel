package com.masters.application.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateMunicipalityCommand(
    @NotNull UUID administrativeDivisionId,
    @NotBlank @Size(max = 32) String code,
    @NotBlank @Size(max = 150) String name,
    @NotNull Boolean active) {
}
