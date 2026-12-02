package api.m2.movements.domain.currencies;

import java.util.List;
import java.util.Optional;

public interface CurrencyRepository {

    List<Currency> findAllByIsDefaultTrue();

    List<Integer> findAllBySymbol(List<String> symbols);

    Optional<Currency> findBySymbol(String symbol);

    Currency save(Currency entity);
}
