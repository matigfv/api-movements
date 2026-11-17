package api.m2.movements.records.movements;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Evolución del precio unitario de un producto en una unidad y moneda. {@code variationPercent}
 * compara el primer y el último punto; es null si hay un solo punto o el primero vale cero.
 */
@RegisterReflectionForBinding
public record ItemPriceSeriesRecord(
        String unit,
        String currency,
        List<Point> points,
        BigDecimal variationPercent) {

    @RegisterReflectionForBinding
    public record Point(LocalDate date, BigDecimal unitPrice) { }
}
