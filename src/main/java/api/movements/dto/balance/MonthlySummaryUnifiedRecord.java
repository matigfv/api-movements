package api.movements.dto.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record MonthlySummaryUnifiedRecord(
        BigDecimal totalIncome,
        BigDecimal totalSpent,
        BigDecimal totalSpentDebit,
        BigDecimal totalSpentCredit,
        BigDecimal net,
        MonthlySummaryComparisonRecord vsPreviousMonth
) {
}
