package api.m2.movements.unit.enums

import api.m2.movements.domain.movements.CreditCycle
import api.m2.movements.shared.exception.BusinessException
import spock.lang.Specification
import spock.lang.Unroll

import java.time.LocalDate
import java.time.YearMonth

class CreditCycleTest extends Specification {

    @Unroll
    def "closing of #month should be the business day before the last business day (#expected)"() {
        expect:
        CreditCycle.closingOf(YearMonth.parse(month)) == LocalDate.parse(expected)

        where:
        month     | expected
        "2026-08" | "2026-08-28"
        "2026-09" | "2026-09-29"
        "2026-10" | "2026-10-29"
        "2026-11" | "2026-11-27"
        "2026-12" | "2026-12-30"
    }

    @Unroll
    def "CLOSING purchase of #date belongs to the #statement statement"() {
        expect:
        CreditCycle.CLOSING.statementMonth(LocalDate.parse(date)) == YearMonth.parse(statement)

        where:
        date         | statement
        "2026-11-03" | "2026-11"
        "2026-11-27" | "2026-11"
        "2026-11-28" | "2026-12"
        "2026-12-30" | "2026-12"
        "2026-12-31" | "2027-01"
    }

    def "ONE_MONTH purchase always belongs to its own calendar month and has no closing date"() {
        expect:
        CreditCycle.ONE_MONTH.statementMonth(LocalDate.of(2026, 11, 30)) == YearMonth.of(2026, 11)
        CreditCycle.ONE_MONTH.closingDate(LocalDate.of(2026, 11, 30)) == null
    }

    def "closingDate of a CLOSING purchase is the closing of its statement"() {
        expect:
        CreditCycle.CLOSING.closingDate(LocalDate.of(2026, 11, 28)) == LocalDate.of(2026, 12, 30)
    }

    def "fromSettingValue should map 0 to ONE_MONTH and 1 to CLOSING and reject anything else"() {
        expect:
        CreditCycle.fromSettingValue(0L) == CreditCycle.ONE_MONTH
        CreditCycle.fromSettingValue(1L) == CreditCycle.CLOSING

        when:
        CreditCycle.fromSettingValue(2L)

        then:
        thrown(BusinessException)
    }
}
