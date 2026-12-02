package api.m2.movements.records.balance;

import lombok.Builder;
import java.math.BigDecimal;
import java.util.List;

@Builder
public record MonthlySummaryUserRecord(
        Long userId,
        String name,
        List<PerCurrency> perCurrency
) {
    @Builder
    public record PerCurrency(
            String currency,
            long movementCount,
            BigDecimal totalSpent
    ) {
    }
}
