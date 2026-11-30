package api.m2.movements.records.movements;

import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RegisterReflectionForBinding
public record ItemPriceSeriesRecord(
        String unit,
        String currency,
        List<Point> points,
        BigDecimal variationPercent) {

    @RegisterReflectionForBinding
    public record Point(LocalDate date, BigDecimal unitPrice) { }
}
