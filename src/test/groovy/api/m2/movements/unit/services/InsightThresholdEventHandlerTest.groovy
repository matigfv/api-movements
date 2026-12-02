package api.m2.movements.unit.services

import api.m2.movements.domain.insights.InsightDirection
import api.m2.movements.domain.notifications.NotificationSeverity
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.dto.currencies.CurrencyRecord
import api.m2.movements.dto.insights.CategoryInsightRecord
import api.m2.movements.dto.movements.MovementRecord
import api.m2.movements.dto.identity.WorkspaceBaseRecord
import api.m2.movements.infrastructure.budgets.BudgetRepository
import api.m2.movements.application.insights.InsightService
import api.m2.movements.application.insights.InsightThresholdEventHandler
import api.m2.movements.application.notifications.NotificationService
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class InsightThresholdEventHandlerTest extends Specification {

    BudgetRepository budgetRepository = Mock(BudgetRepository)
    InsightService insightService = Mock(InsightService)
    NotificationService notificationService = Mock(NotificationService)

    Clock clock = Clock.fixed(Instant.parse("2026-08-15T12:00:00Z"), ZoneOffset.UTC)

    InsightThresholdEventHandler handler

    def setup() {
        handler = new InsightThresholdEventHandler(budgetRepository, insightService, notificationService, clock)
    }

    def buildMovementRecord(BigDecimal amount, String type = "DEBITO", LocalDate date = LocalDate.of(2026, 8, 15)) {
        def category = CategoryRecord.builder().id(1L).description("Supermercado").isActive(true).isDeletable(true).build()
        def currency = CurrencyRecord.builder().symbol("ARS").id(1L).build()
        def metadata = MovementRecord.Metadata.builder()
                .workspace(WorkspaceBaseRecord.builder().id(1L).name("Familia").build())
                .build()
        return MovementRecord.builder()
                .id(1L)
                .amount(amount)
                .description("Compra")
                .date(date)
                .categories([category])
                .currency(currency)
                .type(type)
                .metadata(metadata)
                .items([])
                .build()
    }

    def "onMovementAdded - should notify when the movement makes the category cross the insight threshold"() {
        given:
        def record = buildMovementRecord(new BigDecimal("500"))
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Supermercado", "ARS", 2026, 8) >> new BigDecimal("2000")
        insightService.evaluateCategory(1L, "Supermercado", "ARS", new BigDecimal("1500")) >> Optional.empty()
        insightService.evaluateCategory(1L, "Supermercado", "ARS", new BigDecimal("2000")) >>
                Optional.of(CategoryInsightRecord.builder()
                        .category("Supermercado")
                        .currency(CurrencyRecord.builder().symbol("ARS").id(1L).build())
                        .currentAmount(new BigDecimal("2000"))
                        .averageAmount(new BigDecimal("1000"))
                        .percentDeviation(new BigDecimal("100.00"))
                        .direction(InsightDirection.ABOVE)
                        .build())

        when:
        handler.onMovementAdded(record)

        then:
        1 * notificationService.publish(1L, "Gasto fuera de lo normal",
                "Supermercado — +100.00% vs. promedio de 6 meses", NotificationSeverity.INFO)
    }

    def "onMovementAdded - should not notify again when the category was already flagged"() {
        given:
        def record = buildMovementRecord(new BigDecimal("100"))
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Supermercado", "ARS", 2026, 8) >> new BigDecimal("2100")
        insightService.evaluateCategory(1L, "Supermercado", "ARS", new BigDecimal("2000")) >>
                Optional.of(CategoryInsightRecord.builder()
                        .category("Supermercado")
                        .currency(CurrencyRecord.builder().symbol("ARS").id(1L).build())
                        .currentAmount(new BigDecimal("2000"))
                        .averageAmount(new BigDecimal("1000"))
                        .percentDeviation(new BigDecimal("100.00"))
                        .direction(InsightDirection.ABOVE)
                        .build())

        when:
        handler.onMovementAdded(record)

        then:
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "onMovementAdded - should not notify when the category stays within the normal range"() {
        given:
        def record = buildMovementRecord(new BigDecimal("50"))
        budgetRepository.sumSpentByCategoryAndPeriod(1L, "Supermercado", "ARS", 2026, 8) >> new BigDecimal("1050")
        insightService.evaluateCategory(1L, "Supermercado", "ARS", new BigDecimal("1000")) >> Optional.empty()
        insightService.evaluateCategory(1L, "Supermercado", "ARS", new BigDecimal("1050")) >> Optional.empty()

        when:
        handler.onMovementAdded(record)

        then:
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "onMovementAdded - should ignore INGRESO movements"() {
        given:
        def record = buildMovementRecord(new BigDecimal("500"), "INGRESO")

        when:
        handler.onMovementAdded(record)

        then:
        0 * budgetRepository.sumSpentByCategoryAndPeriod(_ as Long, _ as String, _ as String, _ as int, _ as int)
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "onMovementAdded - should ignore REINTEGRO movements"() {
        given: "un reintegro resta del gasto, nunca lo cruza hacia arriba — spentAfter ya lo tenía"
        def record = buildMovementRecord(new BigDecimal("500"), "REINTEGRO")

        when:
        handler.onMovementAdded(record)

        then:
        0 * budgetRepository.sumSpentByCategoryAndPeriod(_ as Long, _ as String, _ as String, _ as int, _ as int)
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }

    def "onMovementAdded - should ignore movements backdated outside the current month"() {
        given:
        def record = buildMovementRecord(new BigDecimal("500"), "DEBITO", LocalDate.of(2026, 3, 1))

        when:
        handler.onMovementAdded(record)

        then:
        0 * budgetRepository.sumSpentByCategoryAndPeriod(_ as Long, _ as String, _ as String, _ as int, _ as int)
        0 * notificationService.publish(_ as Long, _ as String, _ as String, _ as NotificationSeverity)
    }
}
