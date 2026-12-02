package api.m2.movements.domain.movements;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record ParsedExpense(
        LocalDate date,
        String reference,
        String currencySymbol,
        BigDecimal amount,
        MovementType type
) { }
