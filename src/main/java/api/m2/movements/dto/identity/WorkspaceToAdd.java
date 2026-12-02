package api.m2.movements.dto.identity;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record WorkspaceToAdd(@NotBlank String name, boolean isDefault) {
}
