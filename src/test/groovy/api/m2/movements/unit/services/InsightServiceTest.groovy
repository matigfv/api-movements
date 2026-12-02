package api.m2.movements.unit.services

import api.m2.movements.dto.identity.UserMe
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.insights.InsightDirection
import api.m2.movements.application.currencies.CurrencyMapper
import api.m2.movements.dto.balance.CategoryAmountRecord
import api.m2.movements.dto.balance.MonthlySummaryByCurrencyRecord
import api.m2.movements.dto.balance.MonthlySummaryComparisonRecord
import api.m2.movements.dto.balance.MonthlySummaryResponse
import api.m2.movements.dto.currencies.CurrencyRecord
import api.m2.movements.infrastructure.currencies.CurrencyRepository
import api.m2.movements.application.balance.MonthlySummaryService
import api.m2.movements.application.insights.InsightService
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceQueryService
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class InsightServiceTest extends Specification {

    MonthlySummaryService monthlySummaryService = Mock()
    WorkspaceQueryService workspaceQueryService = Mock()
    UserService userService = Mock()
    CurrencyRepository currencyRepository = Mock()
    CurrencyMapper currencyMapper = Mock()

    Clock clock = Clock.fixed(Instant.parse("2025-06-15T12:00:00Z"), ZoneOffset.UTC)

    InsightService service

    def user = UserMe.builder().id(1L).email("user@test.com").givenName("User").userType("PERSONAL").build()
    def workspaceId = 10L

    def setup() {
        service = new InsightService(monthlySummaryService, workspaceQueryService, userService, clock,
                currencyRepository, currencyMapper)
        userService.getMe() >> user
        def ars = Currency.builder().id(3L).symbol("ARS").description("Peso").enabled(true).build()
        currencyRepository.findBySymbol("ARS") >> Optional.of(ars)
        currencyMapper.toRecord(ars) >> CurrencyRecord.builder().symbol("ARS").id(3L).build()
    }

    private static MonthlySummaryComparisonRecord emptyComparison() {
        MonthlySummaryComparisonRecord.builder()
                .previousMonthIncome(BigDecimal.ZERO)
                .previousMonthSpent(BigDecimal.ZERO)
                .spentDelta(BigDecimal.ZERO)
                .incomeDelta(BigDecimal.ZERO)
                .build()
    }

    private static MonthlySummaryResponse summaryWith(int year, int month, String currency,
                                                        List<CategoryAmountRecord> categories) {
        def byCurrency = MonthlySummaryByCurrencyRecord.builder()
                .currency(currency)
                .movementCount(0L)
                .totalIncome(BigDecimal.ZERO)
                .totalSpent(BigDecimal.ZERO)
                .totalSpentDebit(BigDecimal.ZERO)
                .totalSpentCredit(BigDecimal.ZERO)
                .net(BigDecimal.ZERO)
                .vsPreviousMonth(emptyComparison())
                .spendingByCategory(categories)
                .build()
        MonthlySummaryResponse.builder().year(year).month(month).perCurrency([byCurrency]).build()
    }

    def "getInsights - should verify membership before returning insights"() {
        given:
        monthlySummaryService.getSummary(workspaceId, _ as Integer, _ as Integer) >>
                summaryWith(2025, 6, "ARS", [])

        when:
        service.getInsights(workspaceId)

        then:
        1 * workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, 1L)
    }

    def "getInsights - should not flag and should not crash when category has no spending history"() {
        given: "Supermercado solo aparece este mes, nunca en los 6 meses anteriores"
        monthlySummaryService.getSummary(workspaceId, 2025, 6) >>
                summaryWith(2025, 6, "ARS", [CategoryAmountRecord.builder()
                        .category("Supermercado")
                        .amount(new BigDecimal("500.00"))
                        .build()])
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "ARS", [])
        }

        when:
        def result = service.getInsights(workspaceId)

        then:
        noExceptionThrown()
        result.isEmpty()
    }

    def "getInsights - should flag category well above its 6-month average"() {
        given:
        monthlySummaryService.getSummary(workspaceId, 2025, 6) >>
                summaryWith(2025, 6, "ARS", [CategoryAmountRecord.builder()
                        .category("Supermercado")
                        .amount(new BigDecimal("2000.00"))
                        .build()])
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "ARS",
                            [CategoryAmountRecord.builder()
                                    .category("Supermercado")
                                    .amount(new BigDecimal("1000.00"))
                                    .build()])
        }

        when:
        def result = service.getInsights(workspaceId)

        then:
        result.size() == 1
        result[0].category() == "Supermercado"
        result[0].currency() == CurrencyRecord.builder().symbol("ARS").id(3L).build()
        result[0].currentAmount() == new BigDecimal("2000.00")
        result[0].averageAmount() == new BigDecimal("1000.00")
        result[0].percentDeviation() == new BigDecimal("100.00")
        result[0].direction() == InsightDirection.ABOVE
    }

    def "getInsights - should flag category well below its 6-month average"() {
        given:
        monthlySummaryService.getSummary(workspaceId, 2025, 6) >>
                summaryWith(2025, 6, "ARS", [CategoryAmountRecord.builder().category("Ocio").amount(new BigDecimal("400.00")).build()])
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "ARS",
                            [CategoryAmountRecord.builder()
                                    .category("Ocio")
                                    .amount(new BigDecimal("1000.00"))
                                    .build()])
        }

        when:
        def result = service.getInsights(workspaceId)

        then:
        result.size() == 1
        result[0].category() == "Ocio"
        result[0].percentDeviation() == new BigDecimal("60.00")
        result[0].direction() == InsightDirection.BELOW
    }

    def "getInsights - falls back to a bare CurrencyRecord when the symbol doesn't resolve to a Currency"() {
        given:
        currencyRepository.findBySymbol("XYZ") >> Optional.empty()
        monthlySummaryService.getSummary(workspaceId, 2025, 6) >>
                summaryWith(2025, 6, "XYZ", [CategoryAmountRecord.builder()
                        .category("Supermercado")
                        .amount(new BigDecimal("2000.00"))
                        .build()])
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "XYZ",
                            [CategoryAmountRecord.builder()
                                    .category("Supermercado")
                                    .amount(new BigDecimal("1000.00"))
                                    .build()])
        }

        when:
        def result = service.getInsights(workspaceId)

        then:
        result.size() == 1
        result[0].currency() == CurrencyRecord.builder().symbol("XYZ").build()
    }

    def "getInsights - should not flag category within the normal deviation range"() {
        given: "10% de desviación, por debajo del umbral de 25%"
        monthlySummaryService.getSummary(workspaceId, 2025, 6) >>
                summaryWith(2025, 6, "ARS", [CategoryAmountRecord.builder()
                        .category("Transporte")
                        .amount(new BigDecimal("1100.00"))
                        .build()])
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "ARS",
                            [CategoryAmountRecord.builder()
                                    .category("Transporte")
                                    .amount(new BigDecimal("1000.00"))
                                    .build()])
        }

        when:
        def result = service.getInsights(workspaceId)

        then:
        result.isEmpty()
    }

    def "evaluateCategory - should flag using the given amount instead of the actual monthly total"() {
        given: "el mes actual no tiene ningún gasto en Supermercado todavía, pero se evalúa un monto puntual"
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "ARS",
                            [CategoryAmountRecord.builder()
                                    .category("Supermercado")
                                    .amount(new BigDecimal("1000.00"))
                                    .build()])
        }

        when:
        def result = service.evaluateCategory(workspaceId, "Supermercado", "ARS", new BigDecimal("2000.00"))

        then:
        0 * workspaceQueryService.verifyUserIsMemberOfWorkspace(_ as Long, _ as Long)
        0 * monthlySummaryService.getSummary(workspaceId, 2025, 6)
        result.isPresent()
        result.get().percentDeviation() == new BigDecimal("100.00")
        result.get().direction() == InsightDirection.ABOVE
    }

    def "evaluateCategory - should not flag when the given amount stays within the normal range"() {
        given:
        (1..6).each { monthsAgo ->
            def ym = java.time.YearMonth.of(2025, 6).minusMonths(monthsAgo)
            monthlySummaryService.getSummary(workspaceId, ym.year, ym.monthValue) >>
                    summaryWith(ym.year, ym.monthValue, "ARS",
                            [CategoryAmountRecord.builder()
                                    .category("Supermercado")
                                    .amount(new BigDecimal("1000.00"))
                                    .build()])
        }

        when:
        def result = service.evaluateCategory(workspaceId, "Supermercado", "ARS", new BigDecimal("1100.00"))

        then:
        result.isEmpty()
    }
}
