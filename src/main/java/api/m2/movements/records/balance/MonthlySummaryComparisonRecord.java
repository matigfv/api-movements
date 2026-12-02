package api.m2.movements.records.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record MonthlySummaryComparisonRecord(
        BigDecimal previousMonthIncome,
        BigDecimal previousMonthSpent,
        BigDecimal spentDelta,
        BigDecimal incomeDelta
) {
}
