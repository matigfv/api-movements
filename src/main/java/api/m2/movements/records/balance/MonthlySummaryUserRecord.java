package api.m2.movements.records.balance;

import java.math.BigDecimal;
import java.util.List;

public record MonthlySummaryUserRecord(
        Long userId,
        String name,
        List<PerCurrency> perCurrency
) {
    public record PerCurrency(
            String currency,
            long movementCount,
            BigDecimal totalSpent
    ) {
    }
}
