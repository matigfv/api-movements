package api.m2.movements.records.movements;

import lombok.Builder;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RegisterReflectionForBinding
@Builder
public record ItemPriceSeriesRecord(
        String unit,
        String currency,
        List<Point> points,
        BigDecimal variationPercent) {

    @RegisterReflectionForBinding
    @Builder
    public record Point(LocalDate date, BigDecimal unitPrice) { }
}
