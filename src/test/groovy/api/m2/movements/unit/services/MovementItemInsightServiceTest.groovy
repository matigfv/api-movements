package api.m2.movements.unit.services

import api.m2.movements.domain.movements.MovementItemUnit
import api.m2.movements.infrastructure.movements.ItemPriceRowProjection
import api.m2.movements.infrastructure.movements.MovementItemRepository
import api.m2.movements.application.movements.MovementItemInsightService
import api.m2.movements.application.identity.WorkspaceContextService
import org.springframework.data.domain.Pageable
import spock.lang.Specification

import java.time.LocalDate

class MovementItemInsightServiceTest extends Specification {

    MovementItemRepository movementItemRepository = Mock(MovementItemRepository)
    WorkspaceContextService workspaceContextService = Stub(WorkspaceContextService) {
        getActiveWorkspaceId() >> 7L
    }
    MovementItemInsightService service

    def setup() {
        service = new MovementItemInsightService(movementItemRepository, workspaceContextService)
    }

    def row(String date, MovementItemUnit unit, String quantity, String price, String currency = "ARS") {
        return Stub(ItemPriceRowProjection) {
            getPurchaseDate() >> LocalDate.parse(date)
            getUnit() >> unit
            getQuantity() >> new BigDecimal(quantity)
            getPrice() >> new BigDecimal(price)
            getCurrency() >> currency
        }
    }

    def "getPriceHistory - should divide line price by quantity and compute variation between first and last point"() {
        given:
        movementItemRepository.findPriceRowsByDescription(7L, "papa") >> [
                row("2026-01-10", MovementItemUnit.KILOGRAMO, "2", "1000"),
                row("2026-03-10", MovementItemUnit.KILOGRAMO, "1", "620")
        ]

        when:
        def result = service.getPriceHistory(" papa ")

        then:
        result.size() == 1
        result[0].unit() == "KILOGRAMO"
        result[0].currency() == "ARS"
        result[0].points()*.unitPrice() == [new BigDecimal("500.00"), new BigDecimal("620.00")]
        result[0].variationPercent() == new BigDecimal("24.0")
    }

    def "getPriceHistory - should keep a separate series per unit and currency"() {
        given:
        movementItemRepository.findPriceRowsByDescription(7L, "leche") >> [
                row("2026-01-10", MovementItemUnit.LITRO, "1", "300"),
                row("2026-01-10", MovementItemUnit.UNIDAD, "1", "900"),
                row("2026-02-10", MovementItemUnit.LITRO, "1", "330", "USD")
        ]

        when:
        def result = service.getPriceHistory("leche")

        then:
        result*.unit() == ["LITRO", "UNIDAD", "LITRO"]
        result*.currency() == ["ARS", "ARS", "USD"]
        result.every { it.variationPercent() == null }
    }

    def "getPriceHistory - should return empty without querying when description is blank"() {
        when:
        def result = service.getPriceHistory("  ")

        then:
        result.isEmpty()
        0 * movementItemRepository.findPriceRowsByDescription(_ as Long, _ as String)
    }

    def "getKnownDescriptions - should delegate to the repository scoped to the active workspace"() {
        when:
        def result = service.getKnownDescriptions()

        then:
        1 * movementItemRepository.findDistinctDescriptions(7L, _ as Pageable) >> ["Papa", "Tomate"]
        result == ["Papa", "Tomate"]
    }
}
