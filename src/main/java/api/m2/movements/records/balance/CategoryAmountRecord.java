package api.m2.movements.records.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record CategoryAmountRecord(String category, BigDecimal amount) {
}
