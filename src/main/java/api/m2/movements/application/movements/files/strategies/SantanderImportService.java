package api.m2.movements.application.movements.files.strategies;

import api.m2.movements.infrastructure.movements.pdf.ParserRegistry;
import api.m2.movements.application.category.CategoryAddService;
import api.m2.movements.application.category.rules.CategoryRuleService;
import api.m2.movements.application.movements.MovementAddService;
import api.m2.movements.application.movements.files.ExpenseFileStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SantanderImportService extends ExpenseFileStrategy {

    public SantanderImportService(MovementAddService movementAddService, ParserRegistry parserRegistry,
                                  CategoryAddService categoryAddService, CategoryRuleService categoryRuleService) {
        super(movementAddService, parserRegistry, categoryAddService, categoryRuleService);
    }

    @Override
    public boolean match(String bank) {
        return "SANTANDER".equalsIgnoreCase(bank);
    }

    @Override
    public String getBank() {
        return "SANTANDER";
    }
}
