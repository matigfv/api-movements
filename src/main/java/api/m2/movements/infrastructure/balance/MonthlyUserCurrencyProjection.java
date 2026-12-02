package api.m2.movements.infrastructure.balance;

import java.math.BigDecimal;

public interface MonthlyUserCurrencyProjection {
    Long getUserId();

    String getCurrency();

    long getMovementCount();

    BigDecimal getTotalSpent();
}
