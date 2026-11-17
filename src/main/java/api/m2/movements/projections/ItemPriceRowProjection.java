package api.m2.movements.projections;

import api.m2.movements.enums.MovementItemUnit;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Fila cruda de una línea de desglose con la fecha y moneda de su movimiento — ver
 * {@code MovementItemRepository.findPriceRowsByDescription}. */
public interface ItemPriceRowProjection {
    LocalDate getPurchaseDate();

    MovementItemUnit getUnit();

    BigDecimal getQuantity();

    BigDecimal getPrice();

    String getCurrency();
}
