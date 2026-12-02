package api.m2.movements.records.movements;

import lombok.Builder;
import api.m2.movements.constraints.ValidCuotas;
import api.m2.movements.records.categories.CategoryUpdateRecord;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@ValidCuotas
@Builder
public record MovementToAdd(
        @NotNull(message = "El monto es requerido")
        @Positive(message = "El monto debe ser mayor a cero")
        BigDecimal amount,
        @NotNull(message = "La fecha no puede ser nula")
        LocalDate date,
        @NotBlank(message = "Debe indicar una descripción")
        String description,
        List<CategoryUpdateRecord> categories,
        @NotBlank(message = "Debe indicar un tipo de gasto")
        String type,
        @NotBlank(message = "Debe indicar un tipo de moneda")
        String currency,
        Integer cuotaActual,
        Integer cuotasTotales,
        @NotBlank(message = "Debe indicar un banco al cual cargar el movimiento")
        String bank,
        LocalDate lastCreditPayment,
        List<MovementItemDto> items,
        @Size(max = 36, message = "El clientId no puede superar 36 caracteres")
        String clientId
) {
    @SuppressWarnings("checkstyle:ParameterNumber")
    public MovementToAdd(BigDecimal amount, LocalDate date, String description,
                         List<CategoryUpdateRecord> categories, String type, String currency,
                         Integer cuotaActual, Integer cuotasTotales, String bank,
                         LocalDate lastCreditPayment, List<MovementItemDto> items) {
        this(amount, date, description, categories, type, currency, cuotaActual, cuotasTotales,
                bank, lastCreditPayment, items, null);
    }
}
