package api.m2.movements.unit.services

import api.m2.movements.domain.budgets.Budget
import api.m2.movements.domain.category.Category
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.application.budgets.BudgetMapper
import api.m2.movements.dto.budgets.BudgetToAdd
import api.m2.movements.dto.budgets.BudgetToUpdate
import api.m2.movements.infrastructure.budgets.BudgetRepository
import api.m2.movements.infrastructure.category.CategoryRepository
import api.m2.movements.infrastructure.currencies.CurrencyRepository
import api.m2.movements.application.budgets.BudgetAddService
import api.m2.movements.application.currencies.WorkspaceCurrencyService
import api.m2.movements.application.identity.WorkspaceContextService
import spock.lang.Specification

class BudgetAddServiceTest extends Specification {

    BudgetRepository budgetRepository = Mock()
    BudgetMapper budgetMapper = Mock()
    CategoryRepository categoryRepository = Mock()
    CurrencyRepository currencyRepository = Mock()
    WorkspaceCurrencyService workspaceCurrencyService = Mock()
    WorkspaceContextService workspaceContextService = Mock()

    BudgetAddService service

    def setup() {
        service = new BudgetAddService(
                budgetRepository,
                budgetMapper,
                categoryRepository,
                currencyRepository,
                workspaceCurrencyService,
                workspaceContextService
        )
    }

    def "save - should create budget for the resolved workspace"() {
        given:
        def dto = BudgetToAdd.builder()
                .category("Supermercado")
                .currency("ARS")
                .amount(new BigDecimal("5000.00"))
                .build()
        def budget = Mock(Budget)

        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        budgetMapper.toEntity(dto, categoryRepository, currencyRepository) >> budget

        when:
        service.save(dto)

        then:
        1 * budget.setWorkspaceId(1L)
        1 * budgetRepository.save(budget)
    }

    def "save - should propagate PermissionDeniedException without persisting when caller cannot write"() {
        given:
        def dto = BudgetToAdd.builder()
                .category("Supermercado")
                .currency("ARS")
                .amount(new BigDecimal("5000.00"))
                .build()

        workspaceContextService.getActiveWritableWorkspaceId() >> {
            throw new PermissionDeniedException("Los miembros de solo lectura no pueden crear ni modificar recursos")
        }

        when:
        service.save(dto)

        then:
        thrown(PermissionDeniedException)
        0 * budgetRepository.save(_ as Budget)
    }

    def "save - should delegate workspace resolution to WorkspaceContextService"() {
        given:
        def dto = BudgetToAdd.builder()
                .category("Hogar")
                .currency("USD")
                .amount(new BigDecimal("200.00"))
                .year(2026)
                .month(4)
                .build()
        def budget = Stub(Budget)

        budgetMapper.toEntity(dto, categoryRepository, currencyRepository) >> budget

        when:
        service.save(dto)

        then:
        1 * workspaceContextService.getActiveWritableWorkspaceId() >> 99L
    }

    def "update - should update amount when budget exists"() {
        given:
        def currency = Stub(Currency) { getId() >> 1L; getSymbol() >> "ARS" }
        def category = Stub(Category) { getId() >> 1L; getDescription() >> "Hogar" }
        def budget = Budget.builder()
                .id(10L)
                .workspaceId(1L)
                .currency(currency)
                .category(category)
                .amount(new BigDecimal("1000.00"))
                .build()
        def dto = BudgetToUpdate.builder().amount(new BigDecimal("1500.00")).build()

        budgetRepository.findById(10L) >> Optional.of(budget)

        when:
        service.update(dto, 10L)

        then:
        1 * budgetRepository.save(budget)
        budget.amount == new BigDecimal("1500.00")
    }

    def "update - should throw EntityNotFoundException when budget does not exist"() {
        given:
        budgetRepository.findById(999L) >> Optional.empty()

        when:
        service.update(BudgetToUpdate.builder().amount(new BigDecimal("500.00")).build(), 999L)

        then:
        thrown(EntityNotFoundException)
        0 * budgetRepository.save(_ as Budget)
    }

    def "delete - should remove budget when it exists"() {
        given:
        budgetRepository.existsById(5L) >> true

        when:
        service.delete(5L)

        then:
        1 * budgetRepository.deleteById(5L)
    }

    def "delete - should throw EntityNotFoundException when budget does not exist"() {
        given:
        budgetRepository.existsById(999L) >> false

        when:
        service.delete(999L)

        then:
        thrown(EntityNotFoundException)
        0 * budgetRepository.deleteById(_ as Long)
    }
}
