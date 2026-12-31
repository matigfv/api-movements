package api.movements.infrastructure.balance;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface MonthlyMovementProjection {
    LocalDate getCashDate();

    String getDescription();

    String getType();

    BigDecimal getAmount();

    String getCurrency();
}
