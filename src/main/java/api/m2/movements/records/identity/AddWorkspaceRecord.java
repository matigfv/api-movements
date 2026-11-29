package api.m2.movements.records.identity;

import jakarta.validation.constraints.NotBlank;

public record AddWorkspaceRecord(
        @NotBlank(message = "El nombre del workspace es requerido")
        String description) {
}
