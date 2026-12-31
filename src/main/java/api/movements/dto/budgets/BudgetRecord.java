package api.movements.dto.budgets;

import lombok.Builder;
import api.movements.dto.category.CategoryRecord;
import api.movements.dto.currencies.CurrencyRecord;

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
