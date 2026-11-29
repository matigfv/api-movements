package api.m2.movements.unit.services


import api.m2.movements.entities.WorkspaceCurrency
import api.m2.movements.entities.commons.Currency
import api.m2.movements.enums.MovementType
import api.m2.movements.records.balance.MonthlySummaryResponse
import api.m2.movements.repositories.MovementReportRepository
import api.m2.movements.repositories.WorkspaceCurrencyRepository
import api.m2.movements.services.balance.MonthlySummaryService
import api.m2.movements.records.identity.UserMe
import api.m2.movements.services.user.UserService
import api.m2.movements.services.workspaces.WorkspaceQueryService
import spock.lang.Specification
import spock.lang.Unroll

class MonthlySummaryServiceTest extends Specification {

    MovementReportRepository movementRepository = Mock()
    WorkspaceCurrencyRepository workspaceCurrencyRepository = Mock()
    UserService userService = Mock()
    WorkspaceQueryService workspaceQueryService = Mock()

    MonthlySummaryService service

    def user = new UserMe(1L, "user@test.com", "User", null, "PERSONAL", new UserMe.Metadata(false, true, [], null))

    private static final String DEBITO = MovementType.DEBITO.name()
    private static final String CREDITO = MovementType.CREDITO.name()
    private static final String REINTEGRO = MovementType.REINTEGRO.name()

    def workspaceId = 10L

    def setup() {
        service = new MonthlySummaryService(
                movementRepository, workspaceCurrencyRepository, userService, workspaceQueryService)
        userService.getMe() >> user
    }

    private void stubCurrencies(Long forWorkspaceId, List<String> symbols) {
        def workspaceCurrencies = symbols.collect { symbol ->
            def currency = Stub(Currency) { getSymbol() >> symbol }
            Stub(WorkspaceCurrency) { getCurrency() >> currency }
        }
        workspaceCurrencyRepository.findByWorkspaceId(forWorkspaceId) >> workspaceCurrencies
    }

    private void stubTotalByCurrency(int year, int month, String type, String currency, BigDecimal value) {
        movementRepository.getTotalByTypeAndMonth(1L, year, month, type, currency) >> value
    }

    // El gasto ahora se pide por tipo (DEBITO / CREDITO) por separado y neto de REINTEGRO — la
    // suma menos el reintegro es el total. Estos helpers ponen todo el gasto en DEBITO y
    // REINTEGRO en cero, salvo que el test stubee CREDITO/REINTEGRO aparte.
    private void stubGastoByCurrency(int year, int month, String currency, BigDecimal value) {
        movementRepository.getTotalByTypeAndMonth(1L, year, month, DEBITO, currency) >> value
        movementRepository.getTotalByTypeAndMonth(1L, year, month, CREDITO, currency) >> BigDecimal.ZERO
        movementRepository.getTotalByTypeAndMonth(1L, year, month, REINTEGRO, currency) >> BigDecimal.ZERO
    }

    private void stubGastoInUsd(int year, int month, BigDecimal value) {
        movementRepository.getTotalInUsdByTypeAndMonth(1L, year, month, DEBITO) >> value
        movementRepository.getTotalInUsdByTypeAndMonth(1L, year, month, CREDITO) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypeAndMonth(1L, year, month, REINTEGRO) >> BigDecimal.ZERO
    }

    // El ingreso es solo INGRESO — un REINTEGRO resta del gasto, no suma acá (ver stubGastoByCurrency).
    private void stubIngresoByCurrency(int year, int month, String currency, BigDecimal value) {
        movementRepository.getTotalByTypeAndMonth(1L, year, month, MovementType.INGRESO.name(), currency) >> value
    }

    private void stubIngresoInUsd(int year, int month, BigDecimal value) {
        movementRepository.getTotalInUsdByTypeAndMonth(1L, year, month, MovementType.INGRESO.name()) >> value
    }

    def "getSummary - should call userService exactly once"() {
        given:
        this.stubCurrencies(workspaceId, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        service.getSummary(workspaceId, 2025, 4)

        then:
        1 * userService.getMe() >> user
    }

    def "getSummary - should verify user membership before returning data"() {
        given:
        this.stubCurrencies(workspaceId, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        service.getSummary(workspaceId, 2025, 4)

        then:
        1 * workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, 1L)
    }

    def "getSummary - computes on-demand with SUM against movements, no snapshot"() {
        given:
        this.stubCurrencies(workspaceId, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.getSummary(workspaceId, 2025, 4)

        then:
        result != null
        result.year() == 2025
        result.month() == 4
    }

    def "computeSummary - should return year and month in response"() {
        given:
        this.stubCurrencies(1L, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)

        then:
        result.year() == 2025
        result.month() == 4
    }

    def "computeSummary - should return empty porMoneda when workspace has no currencies configured"() {
        given:
        this.stubCurrencies(1L, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)

        then:
        result.perCurrency().isEmpty()
    }

    def "computeSummary - should return one entry per currency configured in the workspace"() {
        given:
        this.stubCurrencies(1L, ["ARS"])
        stubIngresoByCurrency(2025, 4, "ARS", new BigDecimal("150000.00"))
        stubGastoByCurrency(2025, 4, "ARS", new BigDecimal("87500.00"))
        movementRepository.getTopCategoryByMonth(1L, 2025, 4, "ARS") >> Optional.of("HOGAR")
        stubIngresoByCurrency(2025, 3, "ARS", new BigDecimal("140000.00"))
        stubGastoByCurrency(2025, 3, "ARS", new BigDecimal("95000.00"))
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)
        def ars = result.perCurrency().find { it.currency() == "ARS" }

        then:
        result.perCurrency().size() == 1
        ars.totalIncome() == new BigDecimal("150000.00")
        ars.totalSpent() == new BigDecimal("87500.00")
        ars.net() == new BigDecimal("62500.00")
        ars.topSpendingCategory() == "HOGAR"
    }

    def "computeSummary - CREDITO movements count as gasto, not just DEBITO"() {
        given: "1000 ingresado y 1000 en compras con tarjeta de crédito (CREDITO); sin DEBITO"
        this.stubCurrencies(1L, ["EUR"])
        stubIngresoByCurrency(2025, 4, "EUR", new BigDecimal("1000.00"))
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, DEBITO, "EUR") >> BigDecimal.ZERO
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, CREDITO, "EUR") >> new BigDecimal("1000.00")
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, REINTEGRO, "EUR") >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 3, "EUR", BigDecimal.ZERO)
        stubGastoByCurrency(2025, 3, "EUR", BigDecimal.ZERO)
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        def eur = service.computeSummary(1L, 2025, 4).perCurrency().first()

        then: "el gasto en CREDITO cancela el ingreso — la diferencia real es cero, no 1000"
        eur.totalSpent() == new BigDecimal("1000.00")
        eur.totalSpentCredit() == new BigDecimal("1000.00")
        eur.totalSpentDebit() == BigDecimal.ZERO
        eur.net() == BigDecimal.ZERO
    }

    def "computeSummary - REINTEGRO nets against gasto, not against ingreso"() {
        given: "servicio con 100 en DEBITO y un reintegro de 60 en la misma moneda — el gasto neto es 40"
        this.stubCurrencies(1L, ["ARS"])
        stubIngresoByCurrency(2025, 4, "ARS", BigDecimal.ZERO)
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, DEBITO, "ARS") >> new BigDecimal("100.00")
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, CREDITO, "ARS") >> BigDecimal.ZERO
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, REINTEGRO, "ARS") >> new BigDecimal("60.00")
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 3, "ARS", BigDecimal.ZERO)
        stubGastoByCurrency(2025, 3, "ARS", BigDecimal.ZERO)
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        def ars = service.computeSummary(1L, 2025, 4).perCurrency().first()

        then: "totalSpentDebit sigue siendo el bruto (100); totalSpent y net ya son netos del reintegro"
        ars.totalIncome() == BigDecimal.ZERO
        ars.totalSpentDebit() == new BigDecimal("100.00")
        ars.totalSpent() == new BigDecimal("40.00")
        ars.net() == new BigDecimal("-40.00")
    }

    def "computeSummary - a REINTEGRO bigger than the gasto makes totalSpent negative, not floored at zero"() {
        given:
        this.stubCurrencies(1L, ["ARS"])
        stubIngresoByCurrency(2025, 4, "ARS", BigDecimal.ZERO)
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, DEBITO, "ARS") >> new BigDecimal("40.00")
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, CREDITO, "ARS") >> BigDecimal.ZERO
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, REINTEGRO, "ARS") >> new BigDecimal("100.00")
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 3, "ARS", BigDecimal.ZERO)
        stubGastoByCurrency(2025, 3, "ARS", BigDecimal.ZERO)
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        def ars = service.computeSummary(1L, 2025, 4).perCurrency().first()

        then:
        ars.totalSpent() == new BigDecimal("-60.00")
    }

    def "computeSummary - splits gasto into debito and credito per currency and in USD"() {
        given:
        this.stubCurrencies(1L, ["ARS"])
        stubIngresoByCurrency(2025, 4, "ARS", new BigDecimal("10000.00"))
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, DEBITO, "ARS") >> new BigDecimal("3000.00")
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, CREDITO, "ARS") >> new BigDecimal("2000.00")
        movementRepository.getTotalByTypeAndMonth(1L, 2025, 4, REINTEGRO, "ARS") >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 3, "ARS", BigDecimal.ZERO)
        stubGastoByCurrency(2025, 3, "ARS", BigDecimal.ZERO)
        movementRepository.getTotalInUsdByTypeAndMonth(1L, 2025, 4, MovementType.INGRESO.name()) >> new BigDecimal("100.00")
        movementRepository.getTotalInUsdByTypeAndMonth(1L, 2025, 4, REINTEGRO) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypeAndMonth(1L, 2025, 4, DEBITO) >> new BigDecimal("30.00")
        movementRepository.getTotalInUsdByTypeAndMonth(1L, 2025, 4, CREDITO) >> new BigDecimal("20.00")
        movementRepository.getTotalInUsdByTypeAndMonth(1L, 2025, 3, _ as String) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)
        def ars = result.perCurrency().first()

        then:
        ars.totalSpentDebit() == new BigDecimal("3000.00")
        ars.totalSpentCredit() == new BigDecimal("2000.00")
        ars.totalSpent() == new BigDecimal("5000.00")
        result.totalUsd().totalSpentDebit() == new BigDecimal("30.00")
        result.totalUsd().totalSpentCredit() == new BigDecimal("20.00")
        result.totalUsd().totalSpent() == new BigDecimal("50.00")
    }

    def "computeSummary - should return two entries when workspace has two currencies configured"() {
        given:
        this.stubCurrencies(1L, ["ARS", "USD"])
        movementRepository.getTotalByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalByTypesAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)

        then:
        result.perCurrency().size() == 2
        result.perCurrency().collect { it.currency() }.containsAll(["ARS", "USD"])
    }

    def "computeSummary - should not include a currency removed from the workspace even with historical movements"() {
        given: "ARS tuvo movimientos el mes anterior pero ya no está configurada en el workspace"
        this.stubCurrencies(1L, ["EUR"])
        movementRepository.getTotalByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalByTypesAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)

        then:
        result.perCurrency().size() == 1
        result.perCurrency().collect { it.currency() } == ["EUR"]
        0 * movementRepository.getTotalByTypeAndMonth(1L, _ as Integer, _ as Integer, _ as String, "ARS")
        0 * movementRepository.getTotalByTypesAndMonth(1L, _ as Integer, _ as Integer, _ as List, "ARS")
    }

    def "computeSummary - should return null categoriaConMayorGasto when no DEBITO movements"() {
        given:
        this.stubCurrencies(1L, ["USD"])
        movementRepository.getTotalByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalByTypesAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(1L, 2025, 4, "USD") >> Optional.empty()
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)

        then:
        result.perCurrency().first().topSpendingCategory() == null
    }

    def "computeSummary - should set diferencia negativa when gastado > ingresado"() {
        given:
        this.stubCurrencies(1L, ["ARS"])
        stubIngresoByCurrency(2025, 6, "ARS", new BigDecimal("5000.00"))
        stubGastoByCurrency(2025, 6, "ARS", new BigDecimal("8000.00"))
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 5, "ARS", BigDecimal.ZERO)
        stubGastoByCurrency(2025, 5, "ARS", BigDecimal.ZERO)
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 6)

        then:
        result.perCurrency().first().net() == new BigDecimal("-3000.00")
    }

    def "computeSummary - should calculate comparacion vs mes anterior correctly"() {
        given:
        this.stubCurrencies(1L, ["ARS"])
        stubIngresoByCurrency(2025, 4, "ARS", new BigDecimal("150000.00"))
        stubGastoByCurrency(2025, 4, "ARS", new BigDecimal("87500.00"))
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 3, "ARS", new BigDecimal("140000.00"))
        stubGastoByCurrency(2025, 3, "ARS", new BigDecimal("95000.00"))
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def comparacion = service.computeSummary(1L, 2025, 4).perCurrency().first().vsPreviousMonth()

        then:
        comparacion.previousMonthIncome() == new BigDecimal("140000.00")
        comparacion.previousMonthSpent() == new BigDecimal("95000.00")
        comparacion.spentDelta() == new BigDecimal("-7500.00")
        comparacion.incomeDelta() == new BigDecimal("10000.00")
    }

    def "computeSummary - should return totalUnificadoUSD with converted amounts"() {
        given:
        this.stubCurrencies(1L, [])
        stubIngresoInUsd(2025, 4, new BigDecimal("850.50"))
        stubGastoInUsd(2025, 4, new BigDecimal("610.20"))
        stubIngresoInUsd(2025, 3, new BigDecimal("780.00"))
        stubGastoInUsd(2025, 3, new BigDecimal("590.00"))

        when:
        def usd = service.computeSummary(1L, 2025, 4).totalUsd()

        then:
        usd.totalIncome() == new BigDecimal("850.50")
        usd.totalSpent() == new BigDecimal("610.20")
        usd.net() == new BigDecimal("240.30")
        usd.vsPreviousMonth().previousMonthIncome() == new BigDecimal("780.00")
        usd.vsPreviousMonth().previousMonthSpent() == new BigDecimal("590.00")
        usd.vsPreviousMonth().incomeDelta() == new BigDecimal("70.50")
        usd.vsPreviousMonth().spentDelta() == new BigDecimal("20.20")
    }

    def "computeSummary - should use December of previous year when month is January"() {
        given:
        this.stubCurrencies(1L, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO

        when:
        service.computeSummary(1L, 2025, 1)

        then:
        1 * movementRepository.getTotalInUsdByTypeAndMonth(1L, 2024, 12, MovementType.INGRESO.name()) >> BigDecimal.ZERO
        1 * movementRepository.getTotalInUsdByTypeAndMonth(1L, 2024, 12, REINTEGRO) >> BigDecimal.ZERO
        1 * movementRepository.getTotalInUsdByTypeAndMonth(1L, 2024, 12, DEBITO) >> BigDecimal.ZERO
        1 * movementRepository.getTotalInUsdByTypeAndMonth(1L, 2024, 12, CREDITO) >> BigDecimal.ZERO
    }

    def "computeSummary - should include configured currency with zeros when it has no movements this month"() {
        given: "USD solo tuvo movimientos en marzo, no en abril, pero sigue configurada en el workspace"
        this.stubCurrencies(1L, ["USD"])
        stubIngresoByCurrency(2025, 4, "USD", BigDecimal.ZERO)
        stubGastoByCurrency(2025, 4, "USD", BigDecimal.ZERO)
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        stubIngresoByCurrency(2025, 3, "USD", new BigDecimal("200.00"))
        stubGastoByCurrency(2025, 3, "USD", new BigDecimal("150.00"))
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        def result = service.computeSummary(1L, 2025, 4)
        def usd = result.perCurrency().find { it.currency() == "USD" }

        then:
        usd != null
        usd.totalIncome() == BigDecimal.ZERO
        usd.totalSpent() == BigDecimal.ZERO
        usd.vsPreviousMonth().previousMonthIncome() == new BigDecimal("200.00")
    }

    def "getSummary - should call userService exactly once regardless of currency count"() {
        given:
        this.stubCurrencies(workspaceId, ["ARS", "USD", "EUR"])
        movementRepository.getTotalByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalByTypesAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        service.getSummary(workspaceId, 2025, 4)

        then:
        1 * userService.getMe() >> user
    }

    @Unroll
    def "computeSummary - should return non-null response for year=#year month=#month"() {
        given:
        this.stubCurrencies(1L, [])
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTotalInUsdByTypesAndMonth(*_) >> BigDecimal.ZERO

        when:
        MonthlySummaryResponse result = service.computeSummary(1L, year, month)

        then:
        result != null
        result.year() == year
        result.month() == month

        where:
        year | month
        2024 | 1
        2025 | 6
        2025 | 12
        2026 | 3
    }

    def "computeSummary - includes the movement count per currency"() {
        given:
        this.stubCurrencies(1L, ["ARS"])
        movementRepository.getTotalByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.getTopCategoryByMonth(*_) >> Optional.empty()
        movementRepository.getTotalInUsdByTypeAndMonth(*_) >> BigDecimal.ZERO
        movementRepository.countByMonthAndCurrency(1L, 2025, 4, "ARS") >> 7L

        when:
        def ars = service.computeSummary(1L, 2025, 4).perCurrency().first()

        then:
        ars.movementCount() == 7L
    }

    def "getUserBreakdown - groups rows by user, resolves names, sorts by name"() {
        given:
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, 1L) >> {}
        def rowAna = Stub(api.m2.movements.projections.MonthlyUserCurrencyProjection) {
            getUserId() >> 2L; getCurrency() >> "ARS"; getMovementCount() >> 3L; getTotalSpent() >> new BigDecimal("500.00")
        }
        def rowAnaEur = Stub(api.m2.movements.projections.MonthlyUserCurrencyProjection) {
            getUserId() >> 2L; getCurrency() >> "EUR"; getMovementCount() >> 1L; getTotalSpent() >> new BigDecimal("20.00")
        }
        def rowBeto = Stub(api.m2.movements.projections.MonthlyUserCurrencyProjection) {
            getUserId() >> 5L; getCurrency() >> "ARS"; getMovementCount() >> 2L; getTotalSpent() >> new BigDecimal("300.00")
        }
        movementRepository.getUserTotalsByMonth(workspaceId, 2025, 4) >> [rowBeto, rowAna, rowAnaEur]
        userService.getUserDisplayNamesByIds({ it.toSet() == [2L, 5L].toSet() }) >> [2L: "Ana", 5L: "Beto"]

        when:
        def result = service.getUserBreakdown(workspaceId, 2025, 4)

        then:
        result*.name() == ["Ana", "Beto"]
        result[0].perCurrency()*.currency() == ["ARS", "EUR"]
        result[0].perCurrency()[0].movementCount() == 3L
        result[0].perCurrency()[0].totalSpent() == new BigDecimal("500.00")
        result[1].perCurrency()*.currency() == ["ARS"]
    }

    def "getUserBreakdown - returns empty when nobody loaded a movement"() {
        given:
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, 1L) >> {}
        movementRepository.getUserTotalsByMonth(workspaceId, 2025, 4) >> []

        when:
        def result = service.getUserBreakdown(workspaceId, 2025, 4)

        then:
        result.isEmpty()
        0 * userService.getUserDisplayNamesByIds(_)
    }
}
