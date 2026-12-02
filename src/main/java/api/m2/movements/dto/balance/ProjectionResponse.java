package api.m2.movements.dto.balance;

import lombok.Builder;
import java.math.BigDecimal;
import java.util.List;

@Builder
public record ProjectionResponse(
        BigDecimal currentBalance,
        BigDecimal averageMonthlyNet,
        Integer trailingMonths,
        String currency,
        List<ProjectedPointRecord> projectedPoints
) {
}
