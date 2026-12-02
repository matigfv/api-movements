package api.m2.movements.records.currencies;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record ExchangeRateRecord(LocalDate date, String base, String quote, BigDecimal rate) {
}
