package api.m2.movements.records.currencies;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record CurrencyToAdd(
        @NotBlank(message = "El símbolo es requerido")
        String symbol,

        @NotBlank(message = "La descripción es requerida")
        String description
) {
}
