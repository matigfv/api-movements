package api.movements.dto.income;

import api.movements.dto.currencies.CurrencyRecord;

import java.math.BigDecimal;

public record IncomeRecord(Long id,
                           BigDecimal amount,
                           CurrencyRecord currency,
                           String bank,
                           String accountName) {
}
