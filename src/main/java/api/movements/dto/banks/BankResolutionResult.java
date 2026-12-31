package api.movements.dto.banks;

import lombok.Builder;
import api.movements.domain.banks.Bank;

@Builder
public record BankResolutionResult(Bank bank, boolean wasAdded) {
}
