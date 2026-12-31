package api.movements.dto.balance;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record BalanceByCategoryRecord(String category,
                                      Long year,
                                      Long month,
                                      String currencySymbol,
                                      BigDecimal total) {
}
