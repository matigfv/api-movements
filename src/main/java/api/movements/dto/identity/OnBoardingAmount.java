package api.movements.dto.identity;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record OnBoardingAmount(BigDecimal amount, String accountToAdd, String bank, String currency) {
}
