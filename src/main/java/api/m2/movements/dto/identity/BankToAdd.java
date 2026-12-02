package api.m2.movements.dto.identity;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record BankToAdd(@NotBlank String description, boolean isDefault) {
}
