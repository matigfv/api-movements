package api.m2.movements.unit.services

import api.m2.movements.domain.currencies.WorkspaceCurrency
import api.m2.movements.domain.banks.Bank
import api.m2.movements.domain.currencies.Currency

import api.m2.movements.infrastructure.identity.IdentityGateway
import api.m2.movements.dto.identity.OnboardingStartRequest
import api.m2.movements.dto.identity.UserToAdd
import api.m2.movements.dto.identity.OnboardingStartResponse
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.domain.settings.UserSettingKey
import api.m2.movements.dto.identity.WorkspaceAdded
import api.m2.movements.dto.currencies.CurrencyToAdd
import api.m2.movements.dto.income.IncomeToAdd
import api.m2.movements.dto.identity.BankToAdd
import api.m2.movements.dto.identity.OnBoardingAmount
import api.m2.movements.dto.identity.OnBoardingForm
import api.m2.movements.dto.identity.WorkspaceToAdd
import api.m2.movements.application.banks.BankAddService
import api.m2.movements.application.category.WorkspaceCategoryAssociationService
import api.m2.movements.application.currencies.CurrencyAddService
import api.m2.movements.application.currencies.WorkspaceCurrencyService
import api.m2.movements.application.income.IncomeAddService
import api.m2.movements.application.identity.OnboardingService
import api.m2.movements.application.settings.UserSettingService
import api.m2.movements.application.identity.UserAddService
import spock.lang.Specification

class OnboardingServiceTest extends Specification {

    UserAddService userAddService = Mock(UserAddService)
    IncomeAddService incomeAddService = Mock(IncomeAddService)
    BankAddService bankAddService = Mock(BankAddService)
    WorkspaceCategoryAssociationService workspaceCategoryAssociationService = Mock(WorkspaceCategoryAssociationService)
    UserSettingService userSettingService = Mock(UserSettingService)
    CurrencyAddService currencyAddService = Mock(CurrencyAddService)
    WorkspaceCurrencyService workspaceCurrencyService = Mock(WorkspaceCurrencyService)
    IdentityGateway identityGateway = Mock(IdentityGateway)

    OnboardingService service

    def setup() {
        service = new OnboardingService(userAddService, incomeAddService, bankAddService,
                workspaceCategoryAssociationService, userSettingService, currencyAddService,
                workspaceCurrencyService, identityGateway)
    }

    def user(Long id) {
        return UserMe.builder()
                .id(id)
                .email("test@test.com")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder().isFirstLogin(true).hasSeenTour(false).userRole([]).build())
                .build()
    }

    def userToAdd(String userType = "PERSONAL") {
        return UserToAdd.builder().email("test@test.com").userType(
                userType == "PERSONAL" ? api.m2.movements.domain.identity.UserType.PERSONAL : api.m2.movements.domain.identity.UserType.ENTERPRISE
        ).build()
    }

    def stubStartOnboarding(String userType, UserMe loggedUser, List<WorkspaceAdded> workspaces) {
        def builtUser = userToAdd(userType)
        userAddService.buildUserToAdd(userType) >> builtUser
        identityGateway.startOnboarding(_ as OnboardingStartRequest) >> OnboardingStartResponse.builder().user(loggedUser).workspaces(workspaces).build()
        return builtUser
    }

    def "finish - should create user, accounts, banks, categories and income when all fields are present"() {
        given:
        def amount = OnBoardingAmount.builder()
                .amount(new BigDecimal("1500.00"))
                .accountToAdd("DEFAULT")
                .bank("GALICIA")
                .currency("ARS")
                .build()
        def banks = [BankToAdd.builder().description("GALICIA").isDefault(true).build(), BankToAdd.builder().description("SANTANDER").isDefault(false).build()]
        def categories = ["COMIDA", "TRANSPORTE"]
        def currencies = [CurrencyToAdd.builder().symbol("ARS").description("Peso argentino").build()]
        def workspaces = [WorkspaceToAdd.builder().name("Viajes").isDefault(false).build(), WorkspaceToAdd.builder().name("Casa").isDefault(false).build()]
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd(workspaces)
                .categoriesToAdd(categories)
                .banksToAdd(banks)
                .currenciesToAdd(currencies)
                .build()
        def loggedUser = user(42L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def santanderBank = Stub(Bank) { getId() >> 11L }
        def usd = Stub(Currency) { getId() >> 1L }
        def ars = Stub(Currency) { getId() >> 2L }

        stubStartOnboarding("PERSONAL", loggedUser, [
                WorkspaceAdded.builder().id(100L).description("DEFAULT").build(),
                WorkspaceAdded.builder().id(101L).description("Viajes").build(),
                WorkspaceAdded.builder().id(102L).description("Casa").build(),
        ])
        bankAddService.addBanksToUser(["GALICIA", "SANTANDER"], 42L) >> [GALICIA: galiciaBank, SANTANDER: santanderBank]
        currencyAddService.getDefaultCurrency() >> usd
        currencyAddService.addCurrency("ARS", "Peso argentino") >> ars
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        1 * userSettingService.upsertForUser(42L, UserSettingKey.DEFAULT_WORKSPACE, 100L)
        1 * userSettingService.pushDefaultToIdentity(100L)
        1 * userSettingService.upsertForUser(42L, UserSettingKey.DEFAULT_BANK, 10L)
        1 * userSettingService.upsertForUser(42L, UserSettingKey.DEFAULT_CURRENCY, 900L)
        1 * workspaceCategoryAssociationService.addCategories(100L, categories)
        1 * workspaceCategoryAssociationService.addDefaultCategories(100L)
        1 * workspaceCurrencyService.addDefaultCurrencies(100L)
        1 * currencyAddService.addCurrency("ARS", "Peso argentino") >> ars
        1 * workspaceCurrencyService.ensureCurrencyInWorkspace(100L, ars)
        1 * incomeAddService.loadIncome(_ as IncomeToAdd, 100L) >> { List args ->
            def income = args[0] as IncomeToAdd
            assert income.bank() == "GALICIA"
            assert income.currency().symbol() == "ARS"
            assert income.amount() == new BigDecimal("1500.00")
        }
        1 * userAddService.changeUserFirstLoginStatus(42L)
    }

    def "finish - should use the workspace marked isDefault instead of the DEFAULT-named one"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def workspaces = [WorkspaceToAdd.builder().name("Ahorros").isDefault(false).build(), WorkspaceToAdd.builder().name("Principal").isDefault(true).build()]
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd(workspaces)
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        userAddService.buildUserToAdd("PERSONAL") >> userToAdd()
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(201L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        1 * identityGateway.startOnboarding({ OnboardingStartRequest req ->
            req.workspaces()*.description() == ["Ahorros", "Principal"]
        }) >> OnboardingStartResponse.builder()
                .user(loggedUser)
                .workspaces([
                WorkspaceAdded.builder().id(200L).description("Ahorros").build(),
                WorkspaceAdded.builder().id(201L).description("Principal").build(),
        ])
                .build()
        1 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_WORKSPACE, 201L)
    }

    def "finish - should set first bank as default when no bank has isDefault true"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def banks = [BankToAdd.builder().description("GALICIA").isDefault(false).build(), BankToAdd.builder().description("SANTANDER").isDefault(false).build()]
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd(banks)
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def santanderBank = Stub(Bank) { getId() >> 11L }
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        bankAddService.addBanksToUser(["GALICIA", "SANTANDER"], 1L) >> [GALICIA: galiciaBank, SANTANDER: santanderBank]
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        1 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_BANK, 10L)
        0 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_BANK, 11L)
    }

    def "finish - should set only bank as default when there is exactly one bank"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd([BankToAdd.builder().description("GALICIA").isDefault(false).build()])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        bankAddService.addBanksToUser(["GALICIA"], 1L) >> [GALICIA: galiciaBank]
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        1 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_BANK, 10L)
    }

    def "finish - should respect explicit isDefault when present"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def banks = [BankToAdd.builder().description("GALICIA").isDefault(false).build(), BankToAdd.builder().description("SANTANDER").isDefault(true).build()]
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd(banks)
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def santanderBank = Stub(Bank) { getId() >> 11L }
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        bankAddService.addBanksToUser(["GALICIA", "SANTANDER"], 1L) >> [GALICIA: galiciaBank, SANTANDER: santanderBank]
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_BANK, 10L)
        1 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_BANK, 11L)
    }

    def "finish - should set DEFAULT_CURRENCY to the workspace currency id, not the catalog id"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 5L }
        def usdInWorkspace = Stub(WorkspaceCurrency) { getId() >> 55L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        currencyAddService.getDefaultCurrency() >> usd

        when:
        service.finish(form)

        then:
        1 * currencyAddService.getDefaultCurrency() >> usd
        1 * workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> usdInWorkspace
        1 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_CURRENCY, 55L)
        0 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_CURRENCY, 5L)
    }

    def "finish - should always call addDefaultCategories regardless of categoriesToAdd"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd(["HOGAR"])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        1 * workspaceCategoryAssociationService.addCategories(100L, ["HOGAR"])
        1 * workspaceCategoryAssociationService.addDefaultCategories(100L)
    }

    def "finish - should call addDefaultCategories even when categoriesToAdd is empty"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        1 * workspaceCategoryAssociationService.addCategories(100L, [])
        1 * workspaceCategoryAssociationService.addDefaultCategories(100L)
    }

    def "finish - should skip income when bank is null"() {
        given:
        def amount = OnBoardingAmount.builder()
                .amount(new BigDecimal("1000.00"))
                .accountToAdd("DEFAULT")
                .currency("ARS")
                .build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([WorkspaceToAdd.builder().name("Hogar").isDefault(false).build()])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [
                WorkspaceAdded.builder().id(100L).description("DEFAULT").build(), WorkspaceAdded.builder().id(101L).description("Hogar").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * incomeAddService.loadIncome(_ as IncomeToAdd, _ as Long)
        1 * userAddService.changeUserFirstLoginStatus(1L)
    }

    def "finish - should skip income when currency is null"() {
        given:
        def amount = OnBoardingAmount.builder()
                .amount(new BigDecimal("1000.00"))
                .accountToAdd("DEFAULT")
                .bank("GALICIA")
                .build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("ENTERPRISE")
                .workspacesToAdd([WorkspaceToAdd.builder().name("Gastos").isDefault(false).build()])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(2L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("ENTERPRISE", loggedUser, [
                WorkspaceAdded.builder().id(100L).description("DEFAULT").build(), WorkspaceAdded.builder().id(101L).description("Gastos").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * incomeAddService.loadIncome(_ as IncomeToAdd, _ as Long)
        1 * userAddService.changeUserFirstLoginStatus(2L)
    }

    def "finish - should skip income when amount is null"() {
        given:
        def amount = OnBoardingAmount.builder().accountToAdd("DEFAULT").bank("GALICIA").currency("ARS").build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([WorkspaceToAdd.builder().name("Personal").isDefault(false).build()])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(3L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [
                WorkspaceAdded.builder().id(100L).description("DEFAULT").build(), WorkspaceAdded.builder().id(101L).description("Personal").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * incomeAddService.loadIncome(_ as IncomeToAdd, _ as Long)
        1 * userAddService.changeUserFirstLoginStatus(3L)
    }

    def "finish - should not call addBankToUser or set DEFAULT_BANK when banksToAdd is empty"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(5L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * bankAddService.addBanksToUser(_ as List, _ as Long)
        0 * userSettingService.upsertForUser(_ as Long, UserSettingKey.DEFAULT_BANK, _ as Long)
    }

    def "finish - should not call addCurrency when currenciesToAdd is empty"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd([])
                .build()
        def loggedUser = user(6L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * currencyAddService.addCurrency(_ as String, _ as String)
    }

    def "finish - should create and associate each currency in currenciesToAdd to the workspace"() {
        given:
        def amount = OnBoardingAmount.builder().build()
        def currencies = [CurrencyToAdd.builder().symbol("ARS").description("Peso argentino").build(), CurrencyToAdd.builder().symbol("EUR").description("Euro").build()]
        def form = OnBoardingForm.builder()
                .onBoardingAmount(amount)
                .userType("PERSONAL")
                .workspacesToAdd([])
                .categoriesToAdd([])
                .banksToAdd([])
                .currenciesToAdd(currencies)
                .build()
        def loggedUser = user(7L)
        def usd = Stub(Currency) { getId() >> 1L }
        def ars = Stub(Currency) { getId() >> 2L }
        def eur = Stub(Currency) { getId() >> 3L }

        stubStartOnboarding("PERSONAL", loggedUser, [WorkspaceAdded.builder().id(100L).description("DEFAULT").build()])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }
        currencyAddService.addCurrency("ARS", "Peso argentino") >> ars
        currencyAddService.addCurrency("EUR", "Euro") >> eur

        when:
        service.finish(form)

        then:
        1 * currencyAddService.addCurrency("ARS", "Peso argentino") >> ars
        1 * workspaceCurrencyService.ensureCurrencyInWorkspace(100L, ars)
        1 * currencyAddService.addCurrency("EUR", "Euro") >> eur
        1 * workspaceCurrencyService.ensureCurrencyInWorkspace(100L, eur)
    }
}
