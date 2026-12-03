package api.m2.movements.unit.services

import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.budgets.Budget
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.application.budgets.BudgetMapper
import api.m2.movements.dto.budgets.BudgetRecord
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.dto.currencies.CurrencyRecord
import api.m2.movements.domain.budgets.BudgetRepository
import api.m2.movements.application.budgets.BudgetQueryService
import api.m2.movements.application.identity.WorkspaceContextService
import spock.lang.Specification

class BudgetQueryServiceTest extends Specification {

    BudgetRepository budgetRepository = Mock()
    BudgetMapper budgetMapper = Mock()
    WorkspaceContextService workspaceContextService = Mock()

    BudgetQueryService service

    def setup() {
        service = new BudgetQueryService(budgetRepository, budgetMapper, workspaceContextService)
    }

    def buildBudget(String categoryName, String currencySymbol, BigDecimal amount, Integer year = null, Integer month = null) {
        def category = categoryName == null ? null : Stub(WorkspaceCategory) {
            getId() >> 1L
            getDescription() >> categoryName
            isDeletable() >> false
        }
        def currency = Stub(Currency) { getId() >> 1L; getSymbol() >> currencySymbol }
        return Stub(Budget) {
            getId() >> 1L
            getWorkspaceId() >> 1L
            getCategory() >> category
            getCurrency() >> currency
            getAmount() >> amount
            getYear() >> year
            getMonth() >> month
        }
    }

    def "getByAccount - should return budgets with spent calculated"() {
        given:
        def budget = buildBudget("Supermercado", "ARS", new BigDecimal("5000.00"))
        def expectedRecord = BudgetRecord.builder()
                .id(1L)
                .workspaceId(1L)
                .category(CategoryRecord.builder()
                        .id(1L)
                        .description("Supermercado")
                        .isActive(true)
                        .isDeletable(false)
                        .build())
                .currency(CurrencyRecord.builder().symbol("ARS").id(1L).build())
                .amount(new BigDecimal("5000.00"))
                .spent(new BigDecimal("2000.00"))
                .percentage(new BigDecimal("40.00"))
                .build()

        workspaceContextService.getActiveWorkspaceId() >> 1L
        budgetRepository.findByWorkspaceCurrencyAndPeriod(1L, "ARS", 2026, 4) >> [budget]
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Supermercado", "ARS", 2026, 4) >> new BigDecimal("2000.00")
        budgetMapper.toRecordWithSpent(budget, new BigDecimal("2000.00")) >> expectedRecord

        when:
        def result = service.getByAccount("ARS", 2026, 4)

        then:
        result.size() == 1
        result[0].spent() == new BigDecimal("2000.00")
        result[0].percentage() == new BigDecimal("40.00")
    }

    def "getByAccount - should return empty list when no budgets found"() {
        given:
        workspaceContextService.getActiveWorkspaceId() >> 1L
        budgetRepository.findByWorkspaceCurrencyAndPeriod(1L, "ARS", 2026, 4) >> []

        when:
        def result = service.getByAccount("ARS", 2026, 4)

        then:
        result.isEmpty()
        0 * budgetMapper.toRecordWithSpent(_ as Budget, _ as BigDecimal)
    }

    def "getByAccount - should use zero as spent when category is null"() {
        given:
        def budget = buildBudget(null, "ARS", new BigDecimal("3000.00"))
        def expectedRecord = BudgetRecord.builder()
                .id(1L)
                .workspaceId(1L)
                .currency(CurrencyRecord.builder().symbol("ARS").id(1L).build())
                .amount(new BigDecimal("3000.00"))
                .spent(BigDecimal.ZERO)
                .percentage(BigDecimal.ZERO)
                .build()

        workspaceContextService.getActiveWorkspaceId() >> 1L
        budgetRepository.findByWorkspaceCurrencyAndPeriod(1L, "ARS", 2026, 4) >> [budget]
        budgetMapper.toRecordWithSpent(budget, BigDecimal.ZERO) >> expectedRecord

        when:
        def result = service.getByAccount("ARS", 2026, 4)

        then:
        result.size() == 1
        0 * budgetRepository.sumSpentByCategoryAndPeriod(_, _, _, _, _)
    }

    def "getByAccount - should treat null DB result as zero spent"() {
        given:
        def budget = buildBudget("Hogar", "USD", new BigDecimal("500.00"))
        def expectedRecord = BudgetRecord.builder()
                .id(1L)
                .workspaceId(1L)
                .category(CategoryRecord.builder().id(1L).description("Hogar").isActive(true).isDeletable(false).build())
                .currency(CurrencyRecord.builder().symbol("USD").id(1L).build())
                .amount(new BigDecimal("500.00"))
                .spent(BigDecimal.ZERO)
                .percentage(BigDecimal.ZERO)
                .build()

        workspaceContextService.getActiveWorkspaceId() >> 1L
        budgetRepository.findByWorkspaceCurrencyAndPeriod(1L, "USD", 2026, 4) >> [budget]
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Hogar", "USD", 2026, 4) >> null
        budgetMapper.toRecordWithSpent(budget, BigDecimal.ZERO) >> expectedRecord

        when:
        def result = service.getByAccount("USD", 2026, 4)

        then:
        result.size() == 1
        1 * budgetMapper.toRecordWithSpent(budget, BigDecimal.ZERO) >> expectedRecord
    }

    def "getByAccount - should return all budgets when currency is null"() {
        given:
        def budgetArs = buildBudget("Supermercado", "ARS", new BigDecimal("5000.00"))
        def budgetUsd = buildBudget("Hogar", "USD", new BigDecimal("500.00"))
        def expectedRecordArs = BudgetRecord.builder()
                .id(1L)
                .workspaceId(1L)
                .category(CategoryRecord.builder()
                        .id(1L)
                        .description("Supermercado")
                        .isActive(true)
                        .isDeletable(false)
                        .build())
                .currency(CurrencyRecord.builder().symbol("ARS").id(1L).build())
                .amount(new BigDecimal("5000.00"))
                .spent(new BigDecimal("2000.00"))
                .percentage(new BigDecimal("40.00"))
                .build()
        def expectedRecordUsd = BudgetRecord.builder()
                .id(1L)
                .workspaceId(1L)
                .category(CategoryRecord.builder().id(1L).description("Hogar").isActive(true).isDeletable(false).build())
                .currency(CurrencyRecord.builder().symbol("USD").id(1L).build())
                .amount(new BigDecimal("500.00"))
                .spent(new BigDecimal("100.00"))
                .percentage(new BigDecimal("20.00"))
                .build()

        workspaceContextService.getActiveWorkspaceId() >> 1L
        budgetRepository.findByWorkspaceAndPeriod(1L, 2026, 4) >> [budgetArs, budgetUsd]
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Supermercado", "ARS", 2026, 4) >> new BigDecimal("2000.00")
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Hogar", "USD", 2026, 4) >> new BigDecimal("100.00")
        budgetMapper.toRecordWithSpent(budgetArs, new BigDecimal("2000.00")) >> expectedRecordArs
        budgetMapper.toRecordWithSpent(budgetUsd, new BigDecimal("100.00")) >> expectedRecordUsd

        when:
        def result = service.getByAccount(null, 2026, 4)

        then:
        result.size() == 2
        0 * budgetRepository.findByWorkspaceCurrencyAndPeriod(_, _, _, _)
    }

    def "getByAccount - should sum spent for the whole year on annual budgets (year set, month null)"() {
        given:
        def budget = buildBudget("Vacaciones", "ARS", new BigDecimal("100000.00"), 2026, null)
        def expectedRecord = BudgetRecord.builder()
                .id(1L)
                .workspaceId(1L)
                .category(CategoryRecord.builder()
                        .id(1L)
                        .description("Vacaciones")
                        .isActive(true)
                        .isDeletable(false)
                        .build())
                .currency(CurrencyRecord.builder().symbol("ARS").id(1L).build())
                .amount(new BigDecimal("100000.00"))
                .year(2026)
                .spent(new BigDecimal("40000.00"))
                .percentage(new BigDecimal("40.00"))
                .build()

        workspaceContextService.getActiveWorkspaceId() >> 1L
        budgetRepository.findByWorkspaceCurrencyAndPeriod(1L, "ARS", 2026, 4) >> [budget]
        budgetMapper.toRecordWithSpent(budget, new BigDecimal("40000.00")) >> expectedRecord

        when:
        def result = service.getByAccount("ARS", 2026, 4)

        then:
        1 * budgetRepository.sumSpentByCategoryAndYear(1L, "Vacaciones", "ARS", 2026) >> new BigDecimal("40000.00")
        0 * budgetRepository.sumSpentByCategoryAndPeriod(_, _, _, _, _)
        result.size() == 1
        result[0].spent() == new BigDecimal("40000.00")
    }

    def "getByAccount - should call findByWorkspaceAndPeriod when currency is null"() {
        given:
        workspaceContextService.getActiveWorkspaceId() >> 1L

        when:
        def result = service.getByAccount(null, 2026, 4)

        then:
        1 * budgetRepository.findByWorkspaceAndPeriod(1L, 2026, 4) >> []
        0 * budgetRepository.findByWorkspaceCurrencyAndPeriod(_, _, _, _)
        result.isEmpty()
    }
}
