package api.m2.movements.unit.services

import api.m2.movements.shared.exception.ExchangeRateNotFoundException
import api.m2.movements.domain.currencies.ExchangeRateRecord
import api.m2.movements.application.currencies.ExchangeRateResolver
import api.m2.movements.application.currencies.ExchangeRateService
import spock.lang.Specification

import java.time.LocalDate

class ExchangeRateResolverTest extends Specification {

    ExchangeRateService exchangeRateService = Mock(ExchangeRateService)

    ExchangeRateResolver service

    def setup() {
        service = new ExchangeRateResolver(exchangeRateService)
    }

    def "resolveRate - should return 1 directly for USD without calling Frankfurter"() {
        when:
        def result = service.resolveRate("USD", LocalDate.now())

        then:
        result == BigDecimal.ONE
        0 * exchangeRateService._
    }

    def "resolveRate - should return rate from Frankfurter for non-USD symbol"() {
        given:
        def date = LocalDate.of(2024, 6, 15)
        def rate = ExchangeRateRecord.builder()
                .date(date)
                .base("USD")
                .quote("ARS")
                .rate(new BigDecimal("900.000000"))
                .build()
        exchangeRateService.getRatesOnDate("USD", "ARS", date) >> [rate]

        when:
        def result = service.resolveRate("ARS", date)

        then:
        result == new BigDecimal("900.000000")
    }

    def "resolveRate - should be case-insensitive for symbol matching"() {
        given:
        def date = LocalDate.of(2024, 6, 15)
        def rate = ExchangeRateRecord.builder()
                .date(date)
                .base("USD")
                .quote("EUR")
                .rate(new BigDecimal("0.920000"))
                .build()
        exchangeRateService.getRatesOnDate("USD", "EUR", date) >> [rate]

        when:
        def result = service.resolveRate("eur", date)

        then:
        result == new BigDecimal("0.920000")
    }

    def "resolveRate - should throw ExchangeRateNotFoundException when Frankfurter returns empty list"() {
        given:
        def date = LocalDate.of(2024, 6, 15)
        exchangeRateService.getRatesOnDate("USD", "XYZ", date) >> []

        when:
        service.resolveRate("XYZ", date)

        then:
        thrown(ExchangeRateNotFoundException)
    }

    def "resolveRate - should throw ExchangeRateNotFoundException when Frankfurter throws exception"() {
        given:
        def date = LocalDate.of(2024, 6, 15)
        exchangeRateService.getRatesOnDate("USD", "ARS", date) >> { throw new RuntimeException("timeout") }

        when:
        service.resolveRate("ARS", date)

        then:
        thrown(ExchangeRateNotFoundException)
    }
}
