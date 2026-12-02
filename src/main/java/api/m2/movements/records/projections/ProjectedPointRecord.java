package api.m2.movements.records.projections;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record ProjectedPointRecord(Integer monthsOut, BigDecimal projectedBalance) {
}
