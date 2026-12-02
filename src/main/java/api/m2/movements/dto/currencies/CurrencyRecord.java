package api.m2.movements.dto.currencies;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import jakarta.validation.constraints.NotBlank;

@RegisterReflectionForBinding
@Builder
public record CurrencyRecord(
        @NotBlank(message = "El símbolo de la moneda es requerido")
        String symbol,
        Long id) { }
