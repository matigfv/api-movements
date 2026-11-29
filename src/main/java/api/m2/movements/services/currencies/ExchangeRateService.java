package api.m2.movements.services.currencies;

import api.m2.movements.exceptions.BusinessException;
import api.m2.movements.records.currencies.ExchangeRateRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static api.m2.movements.configuration.CacheConfiguration.CURRENCY_CACHE;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeRateService {

    /** Moneda pivote: todas las cotizaciones y el {@code exchange_rate} guardado son unidades por 1 de esta. */
    public static final String PIVOT_CURRENCY = "USD";

    private static final int FALLBACK_DAYS_RANGE = 7;

    private final ExchangeRateSource exchangeRateSource;

    @Cacheable(cacheNames = CURRENCY_CACHE, key = "'rates_' + #base + '_' + #quotes")
    public List<ExchangeRateRecord> getRates(String base, String quotes) {
        return exchangeRateSource.latest(base, quotes);
    }

    @Cacheable(cacheNames = CURRENCY_CACHE, key = "'rates_' + #base + '_' + #quotes + '_' + #date")
    public List<ExchangeRateRecord> getRatesOnDate(String base, String quotes, LocalDate date) {
        var result = exchangeRateSource.onDate(base, quotes, date);
        if (!result.isEmpty()) {
            return result;
        }
        return exchangeRateSource.between(base, quotes, date.minusDays(FALLBACK_DAYS_RANGE), date)
                .stream()
                .collect(Collectors.groupingBy(ExchangeRateRecord::date))
                .entrySet().stream()
                .max(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .orElse(List.of());
    }

    public BigDecimal convertToUsd(String fromSymbol, BigDecimal amount) {
        if (PIVOT_CURRENCY.equalsIgnoreCase(fromSymbol)) {
            return amount;
        }
        var rates = this.getRates(PIVOT_CURRENCY, fromSymbol.toUpperCase());
        return rates.stream()
                .filter(r -> fromSymbol.equalsIgnoreCase(r.quote()))
                .findFirst()
                .map(r -> amount.divide(r.rate(), 2, RoundingMode.HALF_UP))
                .orElseThrow(() -> new BusinessException(
                        "Cotización no disponible para: " + fromSymbol));
    }
}
