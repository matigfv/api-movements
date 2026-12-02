package api.m2.movements.records.identity;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record AddWorkspaceRecord(
        @NotBlank(message = "El nombre del workspace es requerido")
        String description) {
}
