package api.m2.movements.dto.budgets;

import lombok.Builder;
import api.m2.movements.dto.category.CategoryRecord;
import api.m2.movements.dto.currencies.CurrencyRecord;

import java.math.BigDecimal;

@Builder
public record BudgetRecord(
        Long id,
        Long workspaceId,
        CategoryRecord category,
        CurrencyRecord currency,
        BigDecimal amount,
        Integer year,
        Integer month,
        BigDecimal spent,
        BigDecimal percentage
) {
}
