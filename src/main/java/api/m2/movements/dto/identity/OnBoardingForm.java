package api.m2.movements.dto.identity;

import lombok.Builder;
import api.m2.movements.dto.currencies.CurrencyToAdd;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Builder
public record OnBoardingForm(OnBoardingAmount onBoardingAmount,
                             @NotBlank String userType,
                             @NotNull List<WorkspaceToAdd> workspacesToAdd,
                             @NotNull List<String> categoriesToAdd,
                             @NotNull List<BankToAdd> banksToAdd,
                             @NotNull List<CurrencyToAdd> currenciesToAdd) {
}
