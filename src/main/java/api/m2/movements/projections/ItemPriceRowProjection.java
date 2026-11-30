package api.m2.movements.projections;

import api.m2.movements.enums.MovementItemUnit;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface ItemPriceRowProjection {
    LocalDate getPurchaseDate();

    MovementItemUnit getUnit();

    BigDecimal getQuantity();

    BigDecimal getPrice();

    String getCurrency();
}
