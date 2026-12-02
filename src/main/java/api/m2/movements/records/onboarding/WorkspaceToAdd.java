package api.m2.movements.records.onboarding;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record WorkspaceToAdd(@NotBlank String name, boolean isDefault) {
}
