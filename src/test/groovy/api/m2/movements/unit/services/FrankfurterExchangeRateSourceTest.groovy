package api.m2.movements.unit.services

import api.m2.movements.infrastructure.currencies.FrankfurterClient
import api.m2.movements.infrastructure.currencies.FrankfurterExchangeRateSource
import api.m2.movements.domain.currencies.ExchangeRateRecord
import spock.lang.Specification

import java.time.LocalDate

class FrankfurterExchangeRateSourceTest extends Specification {

    FrankfurterClient client = Mock(FrankfurterClient)
    FrankfurterExchangeRateSource source = new FrankfurterExchangeRateSource(client)

    def "onDate - should query the provider with the same day as from and to"() {
        given:
        def date = LocalDate.of(2024, 6, 15)
        def rate = ExchangeRateRecord.builder().date(date).base("USD").quote("ARS").rate(new BigDecimal("900")).build()

        when:
        def result = source.onDate("USD", "ARS", date)

        then:
        1 * client.getRatesOnDate("USD", "ARS", "2024-06-15", "2024-06-15") >> [rate]
        result == [rate]
    }

    def "latest and between - should delegate to the provider unchanged"() {
        given:
        def from = LocalDate.of(2024, 6, 1)
        def to = LocalDate.of(2024, 6, 15)

        when:
        source.latest("USD", "EUR")
        source.between("USD", "EUR", from, to)

        then:
        1 * client.getRates("USD", "EUR") >> []
        1 * client.getRatesByDateRange("USD", "EUR", from, to) >> []
    }
}
