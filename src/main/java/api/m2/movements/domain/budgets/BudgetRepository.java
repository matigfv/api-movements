package api.m2.movements.domain.budgets;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository {

    Budget save(Budget budget);

    Optional<Budget> findById(Long id);

    boolean existsById(Long id);

    void deleteById(Long id);

    Optional<Budget> findByWorkspaceCategoryDescriptionAndCurrency(
            Long workspaceId, String categoryDescription, String currencySymbol);

    List<Budget> findByWorkspaceCurrencyAndPeriod(Long workspaceId, String currencySymbol, int year, int month);

    List<Budget> findByWorkspaceAndPeriod(Long workspaceId, int year, int month);

    BigDecimal sumSpentByCategoryAndPeriod(
            Long workspaceId, String categoryDescription, String currencySymbol, int year, int month);

    BigDecimal sumSpentByCategoryAndYear(
            Long workspaceId, String categoryDescription, String currencySymbol, int year);
}
