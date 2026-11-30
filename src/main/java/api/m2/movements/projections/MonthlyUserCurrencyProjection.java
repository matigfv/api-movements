package api.m2.movements.projections;

import java.math.BigDecimal;

public interface MonthlyUserCurrencyProjection {
    Long getUserId();

    String getCurrency();

    long getMovementCount();

    BigDecimal getTotalSpent();
}
