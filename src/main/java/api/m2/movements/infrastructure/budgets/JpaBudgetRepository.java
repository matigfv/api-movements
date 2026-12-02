package api.m2.movements.infrastructure.budgets;

import api.m2.movements.domain.budgets.Budget;
import api.m2.movements.domain.budgets.BudgetRepository;
import api.m2.movements.infrastructure.budgets.datasource.jpa.BudgetJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaBudgetRepository implements BudgetRepository {

    private final BudgetJpaRepository jpa;

    @Override
    public Budget save(Budget budget) {
        return this.jpa.save(budget);
    }

    @Override
    public Optional<Budget> findById(Long id) {
        return this.jpa.findById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return this.jpa.existsById(id);
    }

    @Override
    public void deleteById(Long id) {
        this.jpa.deleteById(id);
    }

    @Override
    public Optional<Budget> findByWorkspaceCategoryDescriptionAndCurrency(
            Long workspaceId, String categoryDescription, String currencySymbol) {
        return this.jpa.findByWorkspaceCategoryDescriptionAndCurrency(workspaceId, categoryDescription, currencySymbol);
    }

    @Override
    public List<Budget> findByWorkspaceCurrencyAndPeriod(Long workspaceId, String currencySymbol, int year, int month) {
        return this.jpa.findByWorkspaceCurrencyAndPeriod(workspaceId, currencySymbol, year, month);
    }

    @Override
    public List<Budget> findByWorkspaceAndPeriod(Long workspaceId, int year, int month) {
        return this.jpa.findByWorkspaceAndPeriod(workspaceId, year, month);
    }

    @Override
    public BigDecimal sumSpentByCategoryAndPeriod(
            Long workspaceId, String categoryDescription, String currencySymbol, int year, int month) {
        return this.jpa.sumSpentByCategoryAndPeriod(workspaceId, categoryDescription, currencySymbol, year, month);
    }

    @Override
    public BigDecimal sumSpentByCategoryAndYear(
            Long workspaceId, String categoryDescription, String currencySymbol, int year) {
        return this.jpa.sumSpentByCategoryAndYear(workspaceId, categoryDescription, currencySymbol, year);
    }
}
