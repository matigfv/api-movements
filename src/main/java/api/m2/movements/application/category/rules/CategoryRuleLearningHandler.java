package api.m2.movements.application.category.rules;

import api.m2.movements.event.category.CategoryCorrectedEvent;
import api.m2.movements.infrastructure.category.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CategoryRuleLearningHandler {

    private final CategoryRuleService categoryRuleService;
    private final CategoryRepository categoryRepository;

    @EventListener
    @Transactional
    public void onCategoryCorrected(CategoryCorrectedEvent event) {
        categoryRepository.findById(event.categoryId()).ifPresent(category -> {
            categoryRuleService.learn(event.workspaceId(), event.movementDescription(), category);
            categoryRuleService.applyToUncategorized(event.workspaceId(), event.movementDescription(), category);
        });
    }
}
