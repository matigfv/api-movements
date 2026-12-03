package api.m2.movements.unit.services

import api.m2.movements.domain.category.WorkspaceCategory
import api.m2.movements.domain.banks.Bank
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.movements.Movement

import api.m2.movements.dto.identity.UserMe
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.shared.exception.ExchangeRateNotFoundException
import api.m2.movements.application.movements.MovementMapper
import api.m2.movements.dto.category.CategoryUpdateRecord
import api.m2.movements.dto.movements.MovementToAdd
import api.m2.movements.dto.movements.MovementToUpdate
import api.m2.movements.domain.banks.BankRepository
import api.m2.movements.application.category.CategoryResolver
import api.m2.movements.application.currencies.CurrencyResolver
import api.m2.movements.application.currencies.ExchangeRateResolver
import api.m2.movements.application.movements.CreditCycleService
import api.m2.movements.application.movements.MovementFactory
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceContextService
import spock.lang.Specification

import java.time.LocalDate

class MovementFactoryTest extends Specification {

    CategoryResolver categoryResolver = Mock(CategoryResolver)
    CurrencyResolver currencyResolver = Mock(CurrencyResolver)
    UserService userService = Mock(UserService)
    MovementMapper movementMapper = Mock(MovementMapper)
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    BankRepository bankRepository = Mock(BankRepository)
    ExchangeRateResolver exchangeRateResolver = Mock(ExchangeRateResolver)
    CreditCycleService creditCycleService = Mock(CreditCycleService)

    MovementFactory factory

    def setup() {
        factory = new MovementFactory(
                categoryResolver,
                currencyResolver,
                userService,
                movementMapper,
                workspaceContextService,
                bankRepository,
                exchangeRateResolver,
                creditCycleService
        )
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

    def "create - should build movement with all resolved dependencies"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("100.00"))
                .date(LocalDate.of(2024, 1, 15))
                .description("Test description")
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .type("GASTO")
                .currency("USD")
                .bank("BBVA")
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory) { getId() >> 1L }
        def currency = Stub(Currency) { getSymbol() >> "USD" }
        def bank = Stub(Bank) { getId() >> 5L }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("HOGAR").build()], 1L) >> [category]
        currencyResolver.resolve("USD", 1L) >> currency
        userService.getMe() >> userMe(10L)
        bankRepository.findByDescription("BBVA") >> Optional.of(bank)
        exchangeRateResolver.resolveRate("USD", dto.date()) >> new BigDecimal("1.0")

        when:
        def result = factory.create(dto)

        then:
        result.categories == [category] as Set
        result.currency == currency
        result.ownerId == 10L
        result.workspaceId == 1L
        result.bank == bank
        result.exchangeRate == new BigDecimal("1.0")
    }

    def "create - should not set bank when bank is null in dto"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("50.00"))
                .date(LocalDate.of(2024, 2, 20))
                .description("No bank")
                .categories([CategoryUpdateRecord.builder().description("OCIO").build()])
                .type("GASTO")
                .currency("EUR")
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory)
        def currency = Stub(Currency) { getSymbol() >> "EUR" }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("OCIO").build()], 1L) >> [category]
        currencyResolver.resolve("EUR", 1L) >> currency
        userService.getMe() >> userMe(10L)
        exchangeRateResolver.resolveRate("EUR", dto.date()) >> new BigDecimal("1.08")

        when:
        def result = factory.create(dto)

        then:
        result.bank == null
        0 * bankRepository.findByDescription(_ as String)
    }

    def "create - should set null exchange rate when rate cannot be resolved"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("100.00"))
                .date(LocalDate.of(2024, 1, 15))
                .description("Test")
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .type("GASTO")
                .currency("EUR")
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory)
        def currency = Stub(Currency) { getSymbol() >> "EUR" }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("HOGAR").build()], 1L) >> [category]
        currencyResolver.resolve("EUR", 1L) >> currency
        userService.getMe() >> userMe(10L)
        exchangeRateResolver.resolveRate("EUR", dto.date()) >> {
            throw new ExchangeRateNotFoundException("No se encontró tasa de cambio para EUR en " + dto.date())
        }

        when:
        def result = factory.create(dto)

        then:
        result.exchangeRate == null
    }

    def "create - should compute lastCreditPayment for CREDITO as date + (cuotasTotales - cuotaActual) months"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("300.00"))
                .date(LocalDate.of(2026, 1, 15))
                .description("TV en cuotas")
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .type("CREDITO")
                .currency("ARS")
                .cuotaActual(1)
                .cuotasTotales(3)
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory)
        def currency = Stub(Currency) { getSymbol() >> "ARS" }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("HOGAR").build()], 1L) >> [category]
        currencyResolver.resolve("ARS", 1L) >> currency
        userService.getMe() >> userMe(10L)
        exchangeRateResolver.resolveRate("ARS", dto.date()) >> new BigDecimal("1.0")

        when:
        def result = factory.create(dto)

        then:
        result.lastCreditPayment == LocalDate.of(2026, 3, 15)
    }

    def "create - should use the dto's lastCreditPayment as-is instead of recomputing it, when already provided"() {
        given:
        def alreadyComputed = LocalDate.of(2026, 6, 1)
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("300.00"))
                .date(LocalDate.of(2026, 4, 15))
                .description("TV en cuotas")
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .type("CREDITO")
                .currency("ARS")
                .cuotaActual(3)
                .cuotasTotales(3)
                .lastCreditPayment(alreadyComputed)
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory)
        def currency = Stub(Currency) { getSymbol() >> "ARS" }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("HOGAR").build()], 1L) >> [category]
        currencyResolver.resolve("ARS", 1L) >> currency
        userService.getMe() >> userMe(10L)
        exchangeRateResolver.resolveRate("ARS", dto.date()) >> new BigDecimal("1.0")

        when:
        def result = factory.create(dto)

        then:
        result.lastCreditPayment == alreadyComputed
    }

    def "create - should leave lastCreditPayment null for non-CREDITO movements even with cuota info"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("300.00"))
                .date(LocalDate.of(2026, 1, 15))
                .description("Test")
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .type("GASTO")
                .currency("ARS")
                .cuotaActual(1)
                .cuotasTotales(3)
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory)
        def currency = Stub(Currency) { getSymbol() >> "ARS" }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("HOGAR").build()], 1L) >> [category]
        currencyResolver.resolve("ARS", 1L) >> currency
        userService.getMe() >> userMe(10L)
        exchangeRateResolver.resolveRate("ARS", dto.date()) >> new BigDecimal("1.0")

        when:
        def result = factory.create(dto)

        then:
        result.lastCreditPayment == null
    }

    def "create - should throw EntityNotFoundException when bank not found"() {
        given:
        def dto = MovementToAdd.builder()
                .amount(new BigDecimal("100.00"))
                .date(LocalDate.of(2024, 1, 15))
                .description("Test")
                .categories([CategoryUpdateRecord.builder().description("HOGAR").build()])
                .type("GASTO")
                .currency("USD")
                .bank("UNKNOWN_BANK")
                .build()

        def movement = Movement.builder().build()
        def category = Stub(WorkspaceCategory)
        def currency = Stub(Currency) { getSymbol() >> "USD" }

        movementMapper.toEntity(dto) >> movement
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        categoryResolver.resolveAll([CategoryUpdateRecord.builder().description("HOGAR").build()], 1L) >> [category]
        currencyResolver.resolve("USD", 1L) >> currency
        userService.getMe() >> userMe(10L)
        bankRepository.findByDescription("UNKNOWN_BANK") >> Optional.empty()

        when:
        factory.create(dto)

        then:
        def ex = thrown(EntityNotFoundException)
        ex.message.contains("UNKNOWN_BANK")
    }

    def "applyUpdates - should update currency when provided"() {
        given:
        def newCurrency = Stub(Currency) { getSymbol() >> "ARS" }
        def dto = MovementToUpdate.builder().currency("ARS").build()
        def movement = Movement.builder().build()
        movement.setWorkspaceId(1L)

        currencyResolver.resolve("ARS", 1L) >> newCurrency

        when:
        factory.applyUpdates(dto, movement)

        then:
        movement.currency == newCurrency
    }

    def "applyUpdates - should update categories when provided"() {
        given:
        def newCategory = Stub(WorkspaceCategory) { getDescription() >> "TRANSPORTE" }
        def categoryUpdateRecord = CategoryUpdateRecord.builder().id(5L).description("TRANSPORTE").build()
        def dto = MovementToUpdate.builder().categories([categoryUpdateRecord]).build()
        def movement = Movement.builder().workspaceId(1L).build()

        categoryResolver.resolveAll([categoryUpdateRecord], 1L) >> [newCategory]

        when:
        factory.applyUpdates(dto, movement)

        then:
        movement.categories == [newCategory] as Set
    }

    def "applyUpdates - should not resolve again the categories the movement already has"() {
        given:
        def current = Stub(WorkspaceCategory) { getDescription() >> "HOGAR" }
        def dto = MovementToUpdate.builder()
                .categories([CategoryUpdateRecord.builder().description("hogar ").build()])
                .build()
        def movement = Movement.builder().workspaceId(1L).build()
        movement.setCategories([current] as Set)

        when:
        factory.applyUpdates(dto, movement)

        then:
        movement.categories == [current] as Set
        0 * categoryResolver.resolveAll(_ as List, _ as Long)
    }

    def "applyUpdates - should not update when fields are null"() {
        given:
        def existingCurrency = Stub(Currency) { getSymbol() >> "USD" }
        def existingCategory = Stub(WorkspaceCategory) { getDescription() >> "HOGAR" }
        def dto = MovementToUpdate.builder().build()
        def movement = Movement.builder().build()
        movement.setCurrency(existingCurrency)
        movement.setCategories([existingCategory] as Set)

        when:
        factory.applyUpdates(dto, movement)

        then:
        movement.currency == existingCurrency
        movement.categories == [existingCategory] as Set
        0 * currencyResolver.resolve(_ as String, _ as Long)
        0 * categoryResolver.resolveAll(_ as List, _ as Long)
    }

}
