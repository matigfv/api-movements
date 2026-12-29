package api.m2.movements.infrastructure.balance;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface MonthlyMovementProjection {
    LocalDate getCashDate();

    String getDescription();

    String getType();

    BigDecimal getAmount();

    String getCurrency();
}
