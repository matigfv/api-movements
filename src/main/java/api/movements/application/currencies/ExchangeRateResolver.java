package api.movements.application.currencies;

import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.StringUtils;
import api.movements.shared.exception.ExchangeRateNotFoundException;
import api.movements.domain.currencies.ExchangeRateRecord;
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
        if (Strings.CI.equals(ExchangeRateService.PIVOT_CURRENCY, symbol)) {
            return BigDecimal.ONE;
        }
        try {
            var rates = exchangeRateService.getRatesOnDate(ExchangeRateService.PIVOT_CURRENCY, StringUtils.toRootUpperCase(symbol), date);
            return rates.stream()
                    .filter(r -> Strings.CI.equals(symbol, r.quote()))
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
