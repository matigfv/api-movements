package api.m2.movements.unit.services

import api.m2.movements.domain.banks.Bank
import api.m2.movements.domain.currencies.Currency
import api.m2.movements.domain.income.Income

import api.m2.movements.dto.identity.UserMe
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.application.income.IncomeMapper
import api.m2.movements.dto.currencies.CurrencyRecord
import api.m2.movements.dto.income.IncomeToAdd
import api.m2.movements.infrastructure.banks.BankRepository
import api.m2.movements.infrastructure.income.IncomeRepository
import api.m2.movements.application.currencies.CurrencyResolver
import api.m2.movements.application.identity.WorkspaceContextService
import api.m2.movements.application.income.IncomeAddService
import api.m2.movements.application.identity.UserService
import org.mapstruct.factory.Mappers
import spock.lang.Specification

class IncomeAddServiceTest extends Specification {

    IncomeRepository incomeRepository = Mock(IncomeRepository)
    UserService userService = Mock(UserService)
    IncomeMapper incomeMapper
    WorkspaceContextService workspaceContextService = Mock(WorkspaceContextService)
    CurrencyResolver currencyResolver = Mock(CurrencyResolver)
    BankRepository bankRepository = Mock(BankRepository)

    IncomeAddService service

    def setup() {
        incomeMapper = Mappers.getMapper(IncomeMapper)

        service = new IncomeAddService(
                incomeRepository,
                userService,
                incomeMapper,
                workspaceContextService,
                currencyResolver,
                bankRepository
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

    def "loadIncome - should set bank on income before saving"() {
        given:
        def incomeToAdd = IncomeToAdd.builder()
                .bank("galicia")
                .currency(CurrencyRecord.builder().symbol("ARS").build())
                .amount(new BigDecimal("150000.00"))
                .build()
        def currency = Stub(Currency)
        def bank = Bank.builder().id(1L).description("GALICIA").build()

        userService.getMe() >> userMe(1L)
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        currencyResolver.resolve("ARS", 1L) >> currency
        bankRepository.findByDescription("GALICIA") >> Optional.of(bank)

        when:
        service.loadIncome(incomeToAdd)

        then:
        1 * incomeRepository.save({ Income saved ->
            saved.bank == bank
        })
    }

    def "loadIncome - should sanitize bank name (trim + uppercase) before lookup"() {
        given:
        def incomeToAdd = IncomeToAdd.builder()
                .bank("  bbva  ")
                .currency(CurrencyRecord.builder().symbol("USD").build())
                .amount(new BigDecimal("500.00"))
                .build()
        def bank = Bank.builder().id(2L).description("BBVA").build()

        userService.getMe() >> userMe(1L)
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        currencyResolver.resolve("USD", 1L) >> Stub(Currency)
        bankRepository.findByDescription("BBVA") >> Optional.of(bank)

        when:
        service.loadIncome(incomeToAdd)

        then:
        1 * incomeRepository.save({ Income saved -> saved.bank == bank })
    }

    def "loadIncome - should throw EntityNotFoundException when bank does not exist"() {
        given:
        def incomeToAdd = IncomeToAdd.builder()
                .bank("BANCO_INEXISTENTE")
                .currency(CurrencyRecord.builder().symbol("ARS").build())
                .amount(new BigDecimal("100.00"))
                .build()

        userService.getMe() >> userMe(1L)
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        currencyResolver.resolve("ARS", 1L) >> Stub(Currency)
        bankRepository.findByDescription("BANCO_INEXISTENTE") >> Optional.empty()

        when:
        service.loadIncome(incomeToAdd)

        then:
        thrown(EntityNotFoundException)
        0 * incomeRepository.save(_)
    }

    def "loadIncome - should set user, workspace and currency on income"() {
        given:
        def incomeToAdd = IncomeToAdd.builder()
                .bank("SANTANDER")
                .currency(CurrencyRecord.builder().symbol("ARS").build())
                .amount(new BigDecimal("200000.00"))
                .build()
        def currency = Stub(Currency)
        def bank = Bank.builder().id(3L).description("SANTANDER").build()

        userService.getMe() >> userMe(1L)
        workspaceContextService.getActiveWritableWorkspaceId() >> 1L
        currencyResolver.resolve("ARS", 1L) >> currency
        bankRepository.findByDescription("SANTANDER") >> Optional.of(bank)

        when:
        service.loadIncome(incomeToAdd)

        then:
        1 * incomeRepository.save({ Income saved ->
            saved.userId == 1L &&
            saved.workspaceId == 1L &&
            saved.currency == currency &&
            saved.bank == bank
        })
    }

    def "deleteIncome - should delete income when called"() {
        given:
        def income = Income.builder().id(10L).workspaceId(1L).build()
        incomeRepository.findById(10L) >> Optional.of(income)

        when:
        service.deleteIncome(10L)

        then:
        1 * incomeRepository.delete(income)
    }

    def "deleteIncome - should throw EntityNotFoundException when income does not exist"() {
        given:
        incomeRepository.findById(999L) >> Optional.empty()

        when:
        service.deleteIncome(999L)

        then:
        thrown(EntityNotFoundException)
        0 * incomeRepository.delete(_ as Income)
    }
}
