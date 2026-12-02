package api.m2.movements.application.budgets;

import api.m2.movements.domain.budgets.Budget;
import api.m2.movements.domain.category.Category;
import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.dto.budgets.BudgetToAdd;
import api.m2.movements.dto.budgets.BudgetRecord;
import api.m2.movements.dto.category.CategoryRecord;
import api.m2.movements.dto.currencies.CurrencyRecord;
import api.m2.movements.infrastructure.category.CategoryRepository;
import api.m2.movements.infrastructure.currencies.CurrencyRepository;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.math.BigDecimal;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BudgetMapper {

    @Mapping(target = "category", source = "category", qualifiedByName = "mapCategory")
    @Mapping(target = "currency", source = "currency", qualifiedByName = "mapCurrency")
    @Mapping(target = "workspaceId", ignore = true)
    Budget toEntity(BudgetToAdd budgetToAdd,
                    @Context CategoryRepository categoryRepository,
                    @Context CurrencyRepository currencyRepository);

    @Mapping(target = "spent", expression = "java(java.math.BigDecimal.ZERO)")
    @Mapping(target = "percentage", expression = "java(java.math.BigDecimal.ZERO)")
    BudgetRecord toRecord(Budget budget);

    @Named("mapCategory")
    default Category mapCategory(String categoryName, @Context CategoryRepository categoryRepository) {
        if (categoryName == null) {
            return null;
        }
        return categoryRepository.findByDescription(categoryName)
                .orElseThrow(() -> new EntityNotFoundException("Categoría no encontrada: " + categoryName));
    }

    @Named("mapCurrency")
    default Currency mapCurrency(String symbol, @Context CurrencyRepository currencyRepository) {
        if (symbol == null) {
            return null;
        }
        return currencyRepository.findBySymbol(symbol)
                .orElseThrow(() -> new EntityNotFoundException("Moneda no encontrada: " + symbol));
    }

    default BudgetRecord toRecordWithSpent(Budget budget, BigDecimal spent) {
        BigDecimal percentage = budget.getAmount().compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : spent.multiply(new BigDecimal("100")).divide(budget.getAmount(), 2, java.math.RoundingMode.HALF_UP);
        return BudgetRecord.builder()
                .id(budget.getId())
                .workspaceId(budget.getWorkspaceId())
                .category(budget.getCategory() == null ? null : CategoryRecord.builder()
                        .id(budget.getCategory().getId())
                        .description(budget.getCategory().getDescription())
                        .isActive(true)
                        .isDeletable(budget.getCategory().isDeletable())
                        .build())
                .currency(CurrencyRecord.builder()
                        .symbol(budget.getCurrency().getSymbol())
                        .id(budget.getCurrency().getId())
                        .build())
                .amount(budget.getAmount())
                .year(budget.getYear())
                .month(budget.getMonth())
                .spent(spent)
                .percentage(percentage)
                .build();
    }
}
