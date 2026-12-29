package api.m2.movements.integration

import api.m2.movements.domain.movements.Movement
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.infrastructure.balance.datasource.jpa.MovementReportRepository
import api.m2.movements.infrastructure.movements.datasource.jpa.MovementJpaRepository
import org.springframework.beans.factory.annotation.Autowired

import java.time.LocalDate

class MonthlyReportQueryIntegrationTest extends BaseControllerIntegrationTest {

    @Autowired
    MovementJpaRepository movements

    @Autowired
    MovementReportRepository report

    def "the report lists the movements charged in the month, with their currency"() {
        given:
        [["agosto", "2026-08-03"], ["julio", "2026-07-31"]].each { description, date ->
            movements.saveAndFlush(Movement.builder()
                    .amount(new BigDecimal("10.00"))
                    .description(description)
                    .date(LocalDate.parse(date))
                    .type(MovementType.DEBITO)
                    .currency(testCurrency)
                    .workspaceId(testWorkspaceId)
                    .ownerId(testUserId)
                    .build())
        }

        when:
        def lines = report.getMovementsByMonth(testWorkspaceId, 2026, 8)

        then:
        lines*.description == ["agosto"]
        lines.first().cashDate == LocalDate.parse("2026-08-03")
        lines.first().type == "DEBITO"
        lines.first().currency == testCurrency.symbol
        lines.first().amount == 10.00G
    }
}
