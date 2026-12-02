package api.m2.movements.dto.goals;

import lombok.Builder;
import api.m2.movements.dto.currencies.CurrencyRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Builder
public record GoalRecord(
        Long id,
        Long workspaceId,
        String name,
        BigDecimal targetAmount,
        BigDecimal currentAmount,
        CurrencyRecord currency,
        LocalDate targetDate,
        BigDecimal progressPercent,
        LocalDateTime createdAt
) {
}
