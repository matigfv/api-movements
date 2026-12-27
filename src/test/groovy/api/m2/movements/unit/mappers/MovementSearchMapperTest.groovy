package api.m2.movements.unit.mappers

import api.m2.movements.application.movements.MovementSearchMapper
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.dto.movements.MovementSearchFilterRecord
import org.mapstruct.factory.Mappers
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class MovementSearchMapperTest extends Specification {

    MovementSearchMapper mapper = Mappers.getMapper(MovementSearchMapper)
    Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC)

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
        def criteria = mapper.toCriteria(filter, clock)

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
        def criteria = mapper.toCriteria(MovementSearchFilterRecord.builder().build(), clock)

        then:
        criteria.type() == null
        criteria.isLive() == null
        criteria.closingFrom() == null
    }
}
