package api.m2.movements.unit.services

import api.m2.movements.domain.category.WorkspaceCategoryRepository
import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.category.Category
import api.m2.movements.event.category.CategoryCorrectedEvent
import api.m2.movements.application.category.rules.CategoryRuleLearningHandler
import api.m2.movements.application.category.rules.CategoryRuleService
import spock.lang.Specification

class CategoryRuleLearningHandlerTest extends Specification {

    CategoryRuleService categoryRuleService = Mock(CategoryRuleService)
    WorkspaceCategoryRepository workspaceCategoryRepository = Stub(WorkspaceCategoryRepository)
    CategoryRuleLearningHandler handler

    def setup() {
        handler = new CategoryRuleLearningHandler(categoryRuleService, workspaceCategoryRepository)
    }

    def "onCategoryCorrected - should learn the rule and apply it to uncategorized movements"() {
        given:
        def supermercado = WorkspaceCategory.builder().id(5L).category(Category.builder().id(5L).description("SUPERMERCADO").build()).build()
        workspaceCategoryRepository.findById(5L) >> Optional.of(supermercado)

        when:
        handler.onCategoryCorrected(CategoryCorrectedEvent.builder()
                .workspaceId(1L)
                .movementDescription("Mercadona")
                .categoryId(5L)
                .build())

        then:
        1 * categoryRuleService.learn(1L, "Mercadona", supermercado)
        1 * categoryRuleService.applyToUncategorized(1L, "Mercadona", supermercado)
    }

    def "onCategoryCorrected - should do nothing when the category no longer exists"() {
        given:
        workspaceCategoryRepository.findById(9L) >> Optional.empty()

        when:
        handler.onCategoryCorrected(CategoryCorrectedEvent.builder()
                .workspaceId(1L)
                .movementDescription("Mercadona")
                .categoryId(9L)
                .build())

        then:
        0 * categoryRuleService.learn(_ as Long, _ as String, _ as Category)
        0 * categoryRuleService.applyToUncategorized(_ as Long, _ as String, _ as Category)
    }
}
