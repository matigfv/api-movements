package api.m2.movements.infrastructure.balance;

import java.math.BigDecimal;

public interface MonthlyEvolutionProjection {
    Integer getMonth();
    String getCurrencySymbol();
    BigDecimal getSpent();
    BigDecimal getIncome();
}
