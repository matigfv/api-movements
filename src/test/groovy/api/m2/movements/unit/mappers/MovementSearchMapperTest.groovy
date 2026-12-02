package api.m2.movements.unit.mappers

import api.m2.movements.application.movements.MovementSearchMapper
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.dto.movements.MovementSearchFilterRecord
import org.mapstruct.factory.Mappers
import spock.lang.Specification

import java.time.LocalDate

class MovementSearchMapperTest extends Specification {

    MovementSearchMapper mapper = Mappers.getMapper(MovementSearchMapper)

    def "toCriteria - should copy every filter field"() {
        given:
        def filter = MovementSearchFilterRecord.builder()
                .type([MovementType.CREDITO])
                .currency(["USD"])
                .bank(["Santander"])
                .categories(["HOGAR"])
                .description("super")
                .dateFrom(LocalDate.of(2026, 1, 1))
                .dateTO(LocalDate.of(2026, 1, 31))
                .isLive(false)
                .build()

        when:
        def criteria = mapper.toCriteria(filter)

        then:
        criteria.type() == [MovementType.CREDITO]
        criteria.currency() == ["USD"]
        criteria.bank() == ["Santander"]
        criteria.categories() == ["HOGAR"]
        criteria.description() == "super"
        criteria.dateFrom() == LocalDate.of(2026, 1, 1)
        criteria.dateTO() == LocalDate.of(2026, 1, 31)
        criteria.isLive() == false
    }

    def "toCriteria - should keep nulls so the query skips unset filters"() {
        when:
        def criteria = mapper.toCriteria(MovementSearchFilterRecord.builder().build())

        then:
        criteria.type() == null
        criteria.isLive() == null
    }
}
