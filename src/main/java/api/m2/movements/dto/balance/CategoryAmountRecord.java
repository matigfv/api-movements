package api.m2.movements.dto.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record CategoryAmountRecord(String category, BigDecimal amount) {
}
