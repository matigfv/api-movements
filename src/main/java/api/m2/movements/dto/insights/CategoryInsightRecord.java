package api.m2.movements.dto.insights;

import lombok.Builder;
import api.m2.movements.domain.insights.InsightDirection;
import api.m2.movements.dto.currencies.CurrencyRecord;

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
