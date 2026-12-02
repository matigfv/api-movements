package api.m2.movements.dto.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record BalanceMonthlyEvolutionRecord(
        Integer month,
        String currencySymbol,
        BigDecimal spent,
        BigDecimal savings
) { }
