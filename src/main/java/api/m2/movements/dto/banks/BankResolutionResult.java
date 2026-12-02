package api.m2.movements.dto.banks;

import lombok.Builder;
import api.m2.movements.domain.banks.Bank;

@Builder
public record BankResolutionResult(Bank bank, boolean wasAdded) {
}
