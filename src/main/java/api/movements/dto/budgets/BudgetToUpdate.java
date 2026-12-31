package api.movements.dto.budgets;

import lombok.Builder;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Builder
public record BudgetToUpdate(
        @Positive BigDecimal amount
) {
}
