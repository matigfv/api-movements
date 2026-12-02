package api.m2.movements.unit.services


import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.balance.BalanceEnum
import api.m2.movements.domain.movements.MovementType
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.application.balance.BalanceEvolutionMapper
import api.m2.movements.infrastructure.balance.MonthlyEvolutionProjection
import api.m2.movements.dto.balance.*
import api.m2.movements.domain.currencies.CurrencyRepository
import api.m2.movements.infrastructure.balance.datasource.jpa.MovementReportRepository
import api.m2.movements.application.balance.CalculateBalanceService
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceContextService
import org.mapstruct.factory.Mappers
import spock.lang.Specification
import spock.lang.Unroll

import java.time.LocalDate

class CalculateBalanceServiceTest extends Specification {

    MovementReportRepository movementRepository = Mock()
    UserService userService = Mock()
    CurrencyRepository currencyRepository = Mock()
    BalanceEvolutionMapper balanceEvolutionMapper = Mappers.getMapper(BalanceEvolutionMapper)
    WorkspaceContextService workspaceContextService = Mock()

    CalculateBalanceService service

    def setup() {
        service = new CalculateBalanceService(
                movementRepository,
                userService,
                currencyRepository,
                balanceEvolutionMapper,
                workspaceContextService
        )
        userService.getMe() >> userMe(1L)
        workspaceContextService.getActiveWorkspaceId() >> 1L
    }

    def userMe(Long id) {
        return UserMe.builder()
                .id(id)
                .email("user@test.com")
                .givenName("User")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder().isFirstLogin(false).hasSeenTour(true).userRole([]).build())
                .build()
    }

    def "getBalance - should return ingreso and gasto correctly"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .currencies(["EUR"])
                .build()
        currencyRepository.findAllBySymbol(["EUR"]) >> []

        movementRepository.getBalanceByFilters(
                _ as LocalDate, _ as LocalDate, 1L,
                [MovementType.INGRESO.toString()],
                _ as List<Integer>, _ as List
        ) >> new BigDecimal("1000")

        movementRepository.getBalanceByFilters(
                _ as LocalDate, _ as LocalDate, 1L,
                [MovementType.DEBITO.toString(), MovementType.CREDITO.toString()],
                _ as List<Integer>, _ as List
        ) >> new BigDecimal("400")

        movementRepository.getBalanceByFilters(
                _ as LocalDate, _ as LocalDate, 1L,
                [MovementType.REINTEGRO.toString()],
                _ as List<Integer>, _ as List
        ) >> new BigDecimal("150")

        when:
        def result = service.getBalance(filter)

        then: "el gasto neto es 400 - 150 de reintegro = 250"
        result[BalanceEnum.INGRESO] == new BigDecimal("1000")
        result[BalanceEnum.GASTO] == new BigDecimal("250")
        result.size() == 2
    }

    def "getBalance - should count CREDITO as gasto too, not just DEBITO"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .currencies(["ARS"])
                .build()
        currencyRepository.findAllBySymbol(["ARS"]) >> []
        movementRepository.getBalanceByFilters(*_) >> BigDecimal.ZERO

        when:
        service.getBalance(filter)

        then:
        1 * movementRepository.getBalanceByFilters(
                _ as LocalDate, _ as LocalDate, 1L,
                { List types -> types.containsAll([MovementType.DEBITO.toString(), MovementType.CREDITO.toString()]) },
                _ as List<Integer>, _ as List
        ) >> BigDecimal.ZERO
    }

    def "getBalance - should handle zero values for both ingreso and gasto"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .currencies(["USD"])
                .build()
        currencyRepository.findAllBySymbol(["USD"]) >> []
        movementRepository.getBalanceByFilters(*_) >> BigDecimal.ZERO

        when:
        def result = service.getBalance(filter)

        then:
        result[BalanceEnum.INGRESO] == BigDecimal.ZERO
        result[BalanceEnum.GASTO] == BigDecimal.ZERO
    }

    def "getBalance - should call repository with correct userId from authenticated user"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 6, 30))
                .currencies(["ARS"])
                .build()
        currencyRepository.findAllBySymbol(_) >> []
        movementRepository.getBalanceByFilters(*_) >> BigDecimal.ZERO

        when:
        service.getBalance(filter)

        then: "ingreso + gasto + reintegro"
        3 * movementRepository.getBalanceByFilters(
                _ as LocalDate, _ as LocalDate,
                1L,
                _ as List, _ as List, _ as List
        ) >> BigDecimal.ZERO
    }

    @Unroll
    def "getBalance - should handle multiple currencies: #currencies"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .currencies(currencies)
                .build()
        currencyRepository.findAllBySymbol(currencies) >> []
        movementRepository.getBalanceByFilters(*_) >> new BigDecimal("500")

        when:
        def result = service.getBalance(filter)

        then:
        result.containsKey(BalanceEnum.INGRESO)
        result.containsKey(BalanceEnum.GASTO)

        where:
        currencies          | _
        ["EUR"]             | _
        ["USD", "ARS"]      | _
        ["EUR", "USD", "CHF"] | _
        []                  | _
    }

    def "getBalanceWithCategoryByYear - should delegate to repository with correct params"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 3, 1))
                .endDate(LocalDate.of(2026, 3, 31))
                .currencies(["EUR"])
                .build()
        def expectedResult = [
                BalanceByCategoryRecord.builder()
                        .category("Food")
                        .year(2026)
                        .month(3)
                        .currencySymbol("EUR")
                        .total(new BigDecimal("200"))
                        .build()
        ] as Set

        movementRepository.getBalanceWithCategoryByYear(
                2026, 3, [1], ["EUR"]
        ) >> expectedResult

        when:
        def result = service.getBalanceWithCategoryByYear(filter)

        then:
        result == expectedResult
    }

    def "getBalanceWithCategoryByYear - should derive year and month from startDate (not endDate)"() {
        given: "startDate and endDate are in different months to verify which one is used"
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 3, 1))
                .endDate(LocalDate.of(2026, 9, 30))
                .currencies(["EUR"])
                .build()
        movementRepository.getBalanceWithCategoryByYear(*_) >> ([] as Set)

        when:
        service.getBalanceWithCategoryByYear(filter)

        then: "year and month must come from startDate (2026, 3) — NOT endDate month (9)"
        1 * movementRepository.getBalanceWithCategoryByYear(2026, 3, [1], ["EUR"]) >> ([] as Set)
    }

    def "getBalanceWithCategoryByYear - should return empty set when no data"() {
        given:
        def filter = BalanceFilterRecord.builder()
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .currencies([])
                .build()
        movementRepository.getBalanceWithCategoryByYear(*_) >> ([] as Set)

        when:
        def result = service.getBalanceWithCategoryByYear(filter)

        then:
        result.isEmpty()
    }

    def "getMonthlyEvolution - should return 12 months filled for each currency in results"() {
        given: "repository returns data for 2 months in EUR"
        def proj1 = Stub(MonthlyEvolutionProjection) {
            getMonth()          >> 1
            getCurrencySymbol() >> "EUR"
            getSpent()          >> new BigDecimal("100")
            getIncome()         >> new BigDecimal("150")
        }
        def proj2 = Stub(MonthlyEvolutionProjection) {
            getMonth()          >> 6
            getCurrencySymbol() >> "EUR"
            getSpent()          >> new BigDecimal("200")
            getIncome()         >> new BigDecimal("180")
        }
        movementRepository.findMonthlyEvolution(2026 as Integer, [1L]) >> [proj1, proj2]

        when:
        def result = service.getMonthlyEvolution(2026)

        then: "mapper fills all 12 months for EUR, missing months get BigDecimal.ZERO"
        result.size() == 12
        result.find { it.month() == 1 }.spent()   == new BigDecimal("100")
        result.find { it.month() == 1 }.savings() == new BigDecimal("50")
        result.find { it.month() == 6 }.spent()   == new BigDecimal("200")
        result.find { it.month() == 6 }.savings() == new BigDecimal("-20")
        result.find { it.month() == 3 }.spent()   == BigDecimal.ZERO
        result.find { it.month() == 3 }.savings() == BigDecimal.ZERO
        result.every { it.currencySymbol() == "EUR" }
    }

    def "getMonthlyEvolution - should return empty list when repository has no data"() {
        given: "repository returns no projections"
        movementRepository.findMonthlyEvolution(2026 as Integer, [1L]) >> []

        when:
        def result = service.getMonthlyEvolution(2026)

        then: "mapper returns empty — no currencies to fill"
        result.isEmpty()
    }

    def "getMonthlyEvolution - should return 24 records for 2 currencies"() {
        given: "repository returns data for EUR and USD"
        def eurProj = Stub(MonthlyEvolutionProjection) {
            getMonth()          >> 3
            getCurrencySymbol() >> "EUR"
            getSpent()          >> new BigDecimal("300")
            getIncome()         >> new BigDecimal("300")
        }
        def usdProj = Stub(MonthlyEvolutionProjection) {
            getMonth()          >> 3
            getCurrencySymbol() >> "USD"
            getSpent()          >> new BigDecimal("150")
            getIncome()         >> new BigDecimal("150")
        }
        movementRepository.findMonthlyEvolution(2026 as Integer, [1L]) >> [eurProj, usdProj]

        when:
        def result = service.getMonthlyEvolution(2026)

        then: "12 months per currency = 24 total"
        result.size() == 24
        result.count { it.currencySymbol() == "EUR" } == 12
        result.count { it.currencySymbol() == "USD" } == 12
    }

    def "getMonthlyEvolution - should not call userService (no auth needed)"() {
        given:
        movementRepository.findMonthlyEvolution(_ as Integer, _ as List) >> []

        when:
        service.getMonthlyEvolution(2026)

        then:
        0 * userService.getMe()
    }

    def "calculateRecoveryTime - should compute months to recover from average savings"() {
        given:
        currencyRepository.findBySymbol("ARS") >> Optional.of(Stub(Currency))
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.INGRESO.name()], "ARS") >> new BigDecimal("1000")
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.DEBITO.name(), MovementType.CREDITO.name()], "ARS") >> BigDecimal.ZERO
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.REINTEGRO.name()], "ARS") >> BigDecimal.ZERO

        when:
        def result = service.calculateRecoveryTime(new BigDecimal("3000"), "ars", 3)

        then:
        result.moneda() == "ARS"
        result.mesesConsiderados() == 3
        result.ahorroPromedioMensual() == new BigDecimal("1000")
        result.mesesParaRecuperar() == new BigDecimal("3")
        result.recuperable()
    }

    def "calculateRecoveryTime - should mark as not recoverable when average savings is not positive"() {
        given:
        currencyRepository.findBySymbol("USD") >> Optional.of(Stub(Currency))
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.INGRESO.name()], "USD") >> BigDecimal.ZERO
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.DEBITO.name(), MovementType.CREDITO.name()], "USD") >> new BigDecimal("100")
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.REINTEGRO.name()], "USD") >> BigDecimal.ZERO

        when:
        def result = service.calculateRecoveryTime(new BigDecimal("500"), "USD", 3)

        then:
        !result.recuperable()
        result.mesesParaRecuperar() == null
        result.ahorroPromedioMensual() == new BigDecimal("-100")
    }

    def "calculateRecoveryTime - should throw EntityNotFoundException when currency does not exist"() {
        given:
        currencyRepository.findBySymbol("XYZ") >> Optional.empty()

        when:
        service.calculateRecoveryTime(new BigDecimal("100"), "xyz", 3)

        then:
        thrown(EntityNotFoundException)
    }

    def "calculateRecoveryTime - should query exactly the requested number of past months"() {
        given:
        currencyRepository.findBySymbol("EUR") >> Optional.of(Stub(Currency))
        movementRepository.getTotalByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        service.calculateRecoveryTime(new BigDecimal("100"), "EUR", 6)

        then:
        6 * movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.INGRESO.name()], "EUR") >> BigDecimal.ZERO
        6 * movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.DEBITO.name(), MovementType.CREDITO.name()], "EUR") >> BigDecimal.ZERO
        6 * movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.REINTEGRO.name()], "EUR") >> BigDecimal.ZERO
    }

    def "calculateRecoveryTime - CREDITO movements count as gasto, not just DEBITO"() {
        given: "1000 ingresado y 1000 en compras con tarjeta de crédito (CREDITO); sin DEBITO"
        currencyRepository.findBySymbol("EUR") >> Optional.of(Stub(Currency))
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.INGRESO.name()], "EUR") >> new BigDecimal("1000")
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.DEBITO.name(), MovementType.CREDITO.name()], "EUR") >> new BigDecimal("1000")
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.REINTEGRO.name()], "EUR") >> BigDecimal.ZERO

        when:
        def result = service.calculateRecoveryTime(new BigDecimal("100"), "EUR", 3)

        then: "el gasto en CREDITO cancela el ingreso — el ahorro real es cero, no recuperable"
        !result.recuperable()
        result.ahorroPromedioMensual() == BigDecimal.ZERO
    }

    def "calculateRecoveryTime - REINTEGRO reduces gasto, so it increases the average savings"() {
        given: "1000 ingresado, 1000 gastado en DEBITO, 400 reintegrado — el gasto real es 600"
        currencyRepository.findBySymbol("EUR") >> Optional.of(Stub(Currency))
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.INGRESO.name()], "EUR") >> new BigDecimal("1000")
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.DEBITO.name(), MovementType.CREDITO.name()], "EUR") >> new BigDecimal("1000")
        movementRepository.getTotalByTypesAndMonth(
                1L, _ as Integer, _ as Integer, [MovementType.REINTEGRO.name()], "EUR") >> new BigDecimal("400")

        when:
        def result = service.calculateRecoveryTime(new BigDecimal("100"), "EUR", 3)

        then:
        result.ahorroPromedioMensual() == new BigDecimal("400")
        result.recuperable()
    }
}
