package api.movements.application.currencies;

import org.apache.commons.lang3.Strings;
import org.apache.commons.lang3.StringUtils;
import api.movements.domain.currencies.ExchangeRateSource;

import api.movements.shared.exception.BusinessException;
import api.movements.domain.currencies.ExchangeRateRecord;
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

import static api.movements.shared.config.CacheConfiguration.CURRENCY_CACHE;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExchangeRateService {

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
        if (Strings.CI.equals(PIVOT_CURRENCY, fromSymbol)) {
            return amount;
        }
        var rates = this.getRates(PIVOT_CURRENCY, StringUtils.toRootUpperCase(fromSymbol));
        return rates.stream()
                .filter(r -> Strings.CI.equals(fromSymbol, r.quote()))
                .findFirst()
                .map(r -> amount.divide(r.rate(), 2, RoundingMode.HALF_UP))
                .orElseThrow(() -> new BusinessException(
                        "Cotización no disponible para: " + fromSymbol));
    }
}
