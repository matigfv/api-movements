package api.m2.movements.application.currencies;

import api.m2.movements.shared.exception.ExchangeRateNotFoundException;
import api.m2.movements.domain.currencies.ExchangeRateRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExchangeRateResolver {

    private final ExchangeRateService exchangeRateService;

    public BigDecimal resolveRate(String symbol, LocalDate date) {
        if (ExchangeRateService.PIVOT_CURRENCY.equalsIgnoreCase(symbol)) {
            return BigDecimal.ONE;
        }
        try {
            var rates = exchangeRateService.getRatesOnDate(ExchangeRateService.PIVOT_CURRENCY, symbol.toUpperCase(), date);
            return rates.stream()
                    .filter(r -> symbol.equalsIgnoreCase(r.quote()))
                    .findFirst()
                    .map(ExchangeRateRecord::rate)
                    .orElseThrow(() -> new ExchangeRateNotFoundException(
                            String.format("No se encontró tasa de cambio para %s en %s", symbol, date)));
        } catch (ExchangeRateNotFoundException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error al obtener tasa de cambio para {} en {}: {}", symbol, date, e.getMessage());
            throw new ExchangeRateNotFoundException(symbol, date.toString(), e);
        }
    }
}
