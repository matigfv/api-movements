package api.m2.movements.infrastructure.currencies.datasource.jpa;

import api.m2.movements.domain.currencies.Currency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CurrencyJpaRepository extends JpaRepository<Currency, Long> {
    Optional<Currency> findBySymbol(String symbol);

    @Query(value = """
    select c.id
    from Currency c
    where c.symbol in :symbols
""")
    List<Integer> findAllBySymbol(List<String> symbols);

    List<Currency> findAllByIsDefaultTrue();
}
