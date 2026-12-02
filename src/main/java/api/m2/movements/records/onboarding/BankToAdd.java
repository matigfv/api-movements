package api.m2.movements.records.onboarding;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record BankToAdd(@NotBlank String description, boolean isDefault) {
}
