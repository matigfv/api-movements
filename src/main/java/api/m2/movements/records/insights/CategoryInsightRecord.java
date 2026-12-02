package api.m2.movements.records.insights;

import lombok.Builder;
import api.m2.movements.enums.InsightDirection;
import api.m2.movements.records.currencies.CurrencyRecord;

import java.math.BigDecimal;

@Builder
public record CategoryInsightRecord(
        String category,
        CurrencyRecord currency,
        BigDecimal currentAmount,
        BigDecimal averageAmount,
        BigDecimal percentDeviation,
        InsightDirection direction
) {
}
