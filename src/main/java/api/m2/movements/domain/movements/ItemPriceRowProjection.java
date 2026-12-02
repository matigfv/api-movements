package api.m2.movements.domain.movements;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface ItemPriceRowProjection {
    LocalDate getPurchaseDate();

    MovementItemUnit getUnit();

    BigDecimal getQuantity();

    BigDecimal getPrice();

    String getCurrency();
}
