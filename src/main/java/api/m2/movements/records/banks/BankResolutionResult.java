package api.m2.movements.records.banks;

import lombok.Builder;
import api.m2.movements.entities.commons.Bank;

@Builder
public record BankResolutionResult(Bank bank, boolean wasAdded) {
}
