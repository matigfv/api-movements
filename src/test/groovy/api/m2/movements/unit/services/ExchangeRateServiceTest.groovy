package api.m2.movements.unit.services

import api.m2.movements.shared.exception.BusinessException
import api.m2.movements.domain.currencies.ExchangeRateRecord
import api.m2.movements.application.currencies.ExchangeRateService
import api.m2.movements.domain.currencies.ExchangeRateSource
import spock.lang.Specification

import java.time.LocalDate

class ExchangeRateServiceTest extends Specification {

    ExchangeRateSource exchangeRateSource = Mock(ExchangeRateSource)

    ExchangeRateService service

    def setup() {
        service = new ExchangeRateService(exchangeRateSource)
    }

    def "getRates - should delegate to client and return rates"() {
        given:
        def rate = ExchangeRateRecord.builder()
                .date(LocalDate.now())
                .base("USD")
                .quote("ARS")
                .rate(new BigDecimal("990.00"))
                .build()
        exchangeRateSource.latest("USD", "ARS") >> [rate]

        when:
        def result = service.getRates("USD", "ARS")

        then:
        result == [rate]
    }

    def "getRatesOnDate - should ask the source for that exact date"() {
        given:
        def date = LocalDate.of(2024, 6, 15)
        def rate = ExchangeRateRecord.builder()
                .date(date)
                .base("USD")
                .quote("ARS")
                .rate(new BigDecimal("900.00"))
                .build()
        exchangeRateSource.onDate("USD", "ARS", date) >> [rate]

        when:
        def result = service.getRatesOnDate("USD", "ARS", date)

        then:
        result == [rate]
        0 * exchangeRateSource.between(_, _, _, _)
    }

    def "getRatesOnDate - should fall back to last available date when exact date has no data"() {
        given:
        def sunday = LocalDate.of(2026, 6, 21)
        def friday = LocalDate.of(2026, 6, 19)
        def fridayRate = ExchangeRateRecord.builder()
                .date(friday)
                .base("USD")
                .quote("EUR")
                .rate(new BigDecimal("0.920000"))
                .build()
        def thursdayRate = ExchangeRateRecord.builder()
                .date(friday.minusDays(1))
                .base("USD")
                .quote("EUR")
                .rate(new BigDecimal("0.910000"))
                .build()
        exchangeRateSource.onDate("USD", "EUR", sunday) >> []
        exchangeRateSource.between("USD", "EUR", sunday.minusDays(7), sunday) >> [thursdayRate, fridayRate]

        when:
        def result = service.getRatesOnDate("USD", "EUR", sunday)

        then:
        result == [fridayRate]
    }

    def "getRatesOnDate - should return empty list when no rates found in 7-day lookback"() {
        given:
        def date = LocalDate.of(2026, 6, 21)
        exchangeRateSource.onDate("USD", "XYZ", date) >> []
        exchangeRateSource.between("USD", "XYZ", date.minusDays(7), date) >> []

        when:
        def result = service.getRatesOnDate("USD", "XYZ", date)

        then:
        result == []
    }

    def "convertToUsd - should return amount directly when fromSymbol is USD"() {
        given:
        def amount = new BigDecimal("100.00")

        when:
        def result = service.convertToUsd("USD", amount)

        then:
        result == amount
        0 * exchangeRateSource._
    }

    def "convertToUsd - should convert amount using rate from Frankfurter"() {
        given:
        def rate = ExchangeRateRecord.builder()
                .date(LocalDate.now())
                .base("USD")
                .quote("ARS")
                .rate(new BigDecimal("1000.00"))
                .build()
        exchangeRateSource.latest("USD", "ARS") >> [rate]

        when:
        def result = service.convertToUsd("ARS", new BigDecimal("2500.00"))

        then:
        result == new BigDecimal("2.50")
    }

    def "convertToUsd - should throw BusinessException when symbol is not in Frankfurter response"() {
        given:
        exchangeRateSource.latest("USD", "XYZ") >> []

        when:
        service.convertToUsd("XYZ", new BigDecimal("100.00"))

        then:
        thrown(BusinessException)
    }
}
