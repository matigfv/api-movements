package api.m2.movements.application.movements.files;

import api.m2.movements.infrastructure.movements.pdf.ParserRegistry;
import api.m2.movements.dto.category.CategoryUpdateRecord;
import api.m2.movements.dto.movements.ImportResultRecord;
import api.m2.movements.dto.movements.MovementFileToAdd;
import api.m2.movements.dto.movements.MovementToAdd;
import api.m2.movements.domain.movements.ParsedExpense;
import api.m2.movements.application.category.CategoryAddService;
import api.m2.movements.application.category.rules.CategoryMatcher;
import api.m2.movements.application.category.rules.CategoryRuleService;
import api.m2.movements.application.movements.MovementAddService;
import lombok.RequiredArgsConstructor;

import java.util.List;

@RequiredArgsConstructor
public abstract class ExpenseFileStrategy {
    private static final int NO_INSTALLMENTS = 0;
    private static final int MAX_DESCRIPTION_LENGTH = 60;

    protected final MovementAddService movementAddService;
    protected final ParserRegistry parserRegistry;
    protected final CategoryAddService categoryAddService;
    protected final CategoryRuleService categoryRuleService;

    public abstract boolean match(String bank);

    public abstract String getBank();

    public ImportResultRecord process(MovementFileToAdd movementFileToAdd) {
        var parser = parserRegistry.getParser(this.getBank());

        List<ParsedExpense> expenses = parser.parse(movementFileToAdd.file());
        var matcher = categoryRuleService.matcherFor(movementFileToAdd.workspaceId());

        return movementAddService.saveExpenseAll(expenses.stream().map(e -> this.processExpense(e, matcher)).toList());
    }

    private MovementToAdd processExpense(ParsedExpense e, CategoryMatcher matcher) {
        var category = matcher.match(e.reference())
                .orElseGet(() -> categoryAddService.resolveDefaultCategory(e.reference()).description());
        return MovementToAdd.builder()
                .amount(e.amount())
                .date(e.date())
                .description(this.truncateDescription(e.reference()))
                .categories(List.of(CategoryUpdateRecord.builder().description(category).build()))
                .type(e.type().name())
                .currency(e.currencySymbol())
                .cuotaActual(NO_INSTALLMENTS)
                .cuotasTotales(NO_INSTALLMENTS)
                .bank(this.getBank())
                .build();
    }

    private String truncateDescription(String description) {
        if (description.length() <= MAX_DESCRIPTION_LENGTH) {
            return description;
        }
        return description.substring(0, MAX_DESCRIPTION_LENGTH).trim();
    }
}
