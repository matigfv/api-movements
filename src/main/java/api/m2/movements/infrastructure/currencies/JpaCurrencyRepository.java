package api.m2.movements.infrastructure.currencies;

import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.domain.currencies.CurrencyRepository;
import api.m2.movements.infrastructure.currencies.datasource.jpa.CurrencyJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaCurrencyRepository implements CurrencyRepository {

    private final CurrencyJpaRepository jpa;

    @Override
    public List<Currency> findAllByIsDefaultTrue() {
        return this.jpa.findAllByIsDefaultTrue();
    }

    @Override
    public List<Integer> findAllBySymbol(List<String> symbols) {
        return this.jpa.findAllBySymbol(symbols);
    }

    @Override
    public Optional<Currency> findBySymbol(String symbol) {
        return this.jpa.findBySymbol(symbol);
    }

    @Override
    public Currency save(Currency entity) {
        return this.jpa.save(entity);
    }
}
