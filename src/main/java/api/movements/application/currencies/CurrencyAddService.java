package api.movements.application.currencies;

import org.apache.commons.lang3.StringUtils;
import api.movements.shared.config.CacheConfiguration;
import api.movements.domain.currencies.Currency;
import api.movements.shared.exception.BusinessException;
import api.movements.domain.currencies.CurrencyRepository;
import api.movements.shared.exception.EntityNotFoundException;
import api.movements.shared.exception.ServiceException;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class CurrencyAddService {

    private final CurrencyRepository currencyRepository;

    public Currency addCurrency(String symbol) {
        if (StringUtils.isBlank(symbol)) {
            throw new BusinessException("El simbolo no peude estar vacio");
        }
        String normalizedSymbol = StringUtils.toRootUpperCase(StringUtils.trim(symbol));

        return currencyRepository.findBySymbol(normalizedSymbol)
                .orElseGet(() -> {
                    Currency newCurrency = Currency.builder()
                            .symbol(normalizedSymbol)
                            .description(normalizedSymbol)
                            .build();
                    return currencyRepository.save(newCurrency);
                });
    }

    public Currency addCurrency(String symbol, String description) {
        if (StringUtils.isBlank(symbol)) {
            throw new BusinessException("El símbolo no puede estar vacío");
        }
        if (StringUtils.isBlank(description)) {
            throw new BusinessException("La descripción no puede estar vacía");
        }
        String normalizedSymbol = StringUtils.toRootUpperCase(StringUtils.trim(symbol));

        return currencyRepository.findBySymbol(normalizedSymbol)
                .orElseGet(() -> currencyRepository.save(Currency.builder()
                        .symbol(normalizedSymbol)
                        .description(StringUtils.trim(description))
                        .build()));
    }

    @Cacheable(cacheNames = CacheConfiguration.CURRENCY_CACHE, key = "#symbol.trim().toUpperCase()")
    public Currency findBySymbol(@NotNull(message = "Debe indicar un tipo de moneda") String symbol) {
        var normalizedSymbol = StringUtils.toRootUpperCase(StringUtils.trim(symbol));

        return currencyRepository.findBySymbol(normalizedSymbol)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Currency not found: " + normalizedSymbol
                ));
    }

    @Cacheable(cacheNames = CacheConfiguration.CURRENCY_CACHE, key = "'DEFAULT_CURRENCY'")
    public Currency getDefaultCurrency() {
        var defaultCurrencies = currencyRepository.findAllByIsDefaultTrue();
        if (defaultCurrencies.isEmpty()) {
            throw new ServiceException("No hay ninguna moneda configurada como default");
        }
        if (defaultCurrencies.size() > 1) {
            log.warn("Hay {} monedas marcadas como default, se usa la primera: {}",
                    defaultCurrencies.size(), defaultCurrencies.getFirst().getSymbol());
        }

        return defaultCurrencies.getFirst();
    }
}