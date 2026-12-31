package api.movements.dto.insights;

import lombok.Builder;
import api.movements.domain.insights.InsightDirection;
import api.movements.dto.currencies.CurrencyRecord;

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
