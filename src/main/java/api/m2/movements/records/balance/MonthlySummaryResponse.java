package api.m2.movements.records.balance;

import lombok.Builder;
import java.util.List;

@Builder
public record MonthlySummaryResponse(
        Integer year,
        Integer month,
        MonthlySummaryUnifiedRecord totalUsd,
        List<MonthlySummaryByCurrencyRecord> perCurrency
) {
}
