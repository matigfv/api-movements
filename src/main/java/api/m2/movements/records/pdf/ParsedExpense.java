package api.m2.movements.records.pdf;

import api.m2.movements.enums.MovementType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ParsedExpense(
        LocalDate date,
        String reference,
        String currencySymbol,
        BigDecimal amount,
        MovementType type
) { }
