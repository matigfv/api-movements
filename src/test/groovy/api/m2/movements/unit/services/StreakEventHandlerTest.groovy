package api.m2.movements.unit.services

import api.m2.movements.dto.identity.UserBaseRecord
import api.m2.movements.dto.category.CategoryRecord
import api.m2.movements.dto.currencies.CurrencyRecord
import api.m2.movements.dto.movements.MovementRecord
import api.m2.movements.dto.identity.WorkspaceBaseRecord
import api.m2.movements.application.gamification.StreakEventHandler
import api.m2.movements.application.gamification.StreakService
import spock.lang.Specification

import java.time.LocalDate
import java.time.LocalDateTime

class StreakEventHandlerTest extends Specification {

    StreakService streakService = Mock()

    StreakEventHandler handler

    def setup() {
        handler = new StreakEventHandler(streakService)
    }

    def buildMovementRecord(LocalDateTime createdAt) {
        def category = CategoryRecord.builder().id(1L).description("Comida").isActive(true).isDeletable(true).build()
        def currency = CurrencyRecord.builder().symbol("ARS").id(1L).build()
        def metadata = MovementRecord.Metadata.builder()
                .owner(UserBaseRecord.builder().givenName("Mati").id(2L).build())
                .workspace(WorkspaceBaseRecord.builder().id(1L).name("Familia").build())
                .build()
        return MovementRecord.builder()
                .id(1L)
                .amount(new BigDecimal("1000"))
                .description("Super")
                .date(LocalDate.of(2026, 8, 20))
                .createdAt(createdAt)
                .categories([category])
                .currency(currency)
                .type("DEBITO")
                .metadata(metadata)
                .items([])
                .build()
    }

    def "onMovementAdded - forwards the owner, workspace and created-at date to the streak service"() {
        given:
        def record = buildMovementRecord(LocalDateTime.of(2026, 8, 20, 14, 30))

        when:
        handler.onMovementAdded(record)

        then:
        1 * streakService.recordActivity(2L, 1L, LocalDate.of(2026, 8, 20))
    }
}
