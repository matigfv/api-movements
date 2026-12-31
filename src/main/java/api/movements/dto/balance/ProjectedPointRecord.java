package api.movements.dto.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record ProjectedPointRecord(Integer monthsOut, BigDecimal projectedBalance) {
}
