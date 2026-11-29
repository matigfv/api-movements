package api.m2.movements.unit.services

import api.m2.movements.entities.WorkspaceCurrency
import api.m2.movements.entities.commons.Bank
import api.m2.movements.entities.commons.Currency

import api.m2.movements.clients.identity.IdentityGateway
import api.m2.movements.records.identity.OnboardingStartRequest
import api.m2.movements.records.identity.UserToAdd
import api.m2.movements.records.identity.OnboardingStartResponse
import api.m2.movements.records.identity.UserMe
import api.m2.movements.enums.UserSettingKey
import api.m2.movements.records.identity.WorkspaceAdded
import api.m2.movements.records.currencies.CurrencyToAdd
import api.m2.movements.records.income.IncomeToAdd
import api.m2.movements.records.onboarding.BankToAdd
import api.m2.movements.records.onboarding.OnBoardingAmount
import api.m2.movements.records.onboarding.OnBoardingForm
import api.m2.movements.records.onboarding.WorkspaceToAdd
import api.m2.movements.services.banks.BankAddService
import api.m2.movements.services.category.WorkspaceCategoryAssociationService
import api.m2.movements.services.currencies.CurrencyAddService
import api.m2.movements.services.currencies.WorkspaceCurrencyService
import api.m2.movements.services.income.IncomeAddService
import api.m2.movements.services.onboarding.OnboardingService
import api.m2.movements.services.settings.UserSettingService
import api.m2.movements.services.user.UserAddService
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
        return new UserMe(id, "test@test.com", null, null, "PERSONAL", new UserMe.Metadata(true, false, [], null))
    }

    def userToAdd(String userType = "PERSONAL") {
        return UserToAdd.builder().email("test@test.com").userType(
                userType == "PERSONAL" ? api.m2.movements.enums.UserType.PERSONAL : api.m2.movements.enums.UserType.ENTERPRISE
        ).build()
    }

    /** Registra el mock combinado que reemplaza a userAddService.createLogInUser + workspaceAddService.createWorkspaces. */
    def stubStartOnboarding(String userType, UserMe loggedUser, List<WorkspaceAdded> workspaces) {
        def builtUser = userToAdd(userType)
        userAddService.buildUserToAdd(userType) >> builtUser
        identityGateway.startOnboarding(_ as OnboardingStartRequest) >> new OnboardingStartResponse(loggedUser, workspaces)
        return builtUser
    }

    def "finish - should create user, accounts, banks, categories and income when all fields are present"() {
        given:
        def amount = new OnBoardingAmount(new BigDecimal("1500.00"), "DEFAULT", "GALICIA", "ARS")
        def banks = [new BankToAdd("GALICIA", true), new BankToAdd("SANTANDER", false)]
        def categories = ["COMIDA", "TRANSPORTE"]
        def currencies = [new CurrencyToAdd("ARS", "Peso argentino")]
        def workspaces = [new WorkspaceToAdd("Viajes", false), new WorkspaceToAdd("Casa", false)]
        def form = new OnBoardingForm(amount, "PERSONAL", workspaces, categories, banks, currencies)
        def loggedUser = user(42L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def santanderBank = Stub(Bank) { getId() >> 11L }
        def usd = Stub(Currency) { getId() >> 1L }
        def ars = Stub(Currency) { getId() >> 2L }

        stubStartOnboarding("PERSONAL", loggedUser, [
                new WorkspaceAdded(100L, "DEFAULT"),
                new WorkspaceAdded(101L, "Viajes"),
                new WorkspaceAdded(102L, "Casa"),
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def workspaces = [new WorkspaceToAdd("Ahorros", false), new WorkspaceToAdd("Principal", true)]
        def form = new OnBoardingForm(amount, "PERSONAL", workspaces, [], [], [])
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
        }) >> new OnboardingStartResponse(loggedUser, [
                new WorkspaceAdded(200L, "Ahorros"),
                new WorkspaceAdded(201L, "Principal"),
        ])
        1 * userSettingService.upsertForUser(1L, UserSettingKey.DEFAULT_WORKSPACE, 201L)
    }

    def "finish - should set first bank as default when no bank has isDefault true"() {
        given:
        def amount = new OnBoardingAmount(null, null, null, null)
        def banks = [new BankToAdd("GALICIA", false), new BankToAdd("SANTANDER", false)]
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], banks, [])
        def loggedUser = user(1L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def santanderBank = Stub(Bank) { getId() >> 11L }
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], [new BankToAdd("GALICIA", false)], [])
        def loggedUser = user(1L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def banks = [new BankToAdd("GALICIA", false), new BankToAdd("SANTANDER", true)]
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], banks, [])
        def loggedUser = user(1L)
        def galiciaBank = Stub(Bank) { getId() >> 10L }
        def santanderBank = Stub(Bank) { getId() >> 11L }
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], [], [])
        def loggedUser = user(1L)
        // Ids distintos a propósito: DEFAULT_CURRENCY debe guardar el de WorkspaceCurrency (55),
        // que es el que expone GET /workspace/currencies, y no el del catálogo global (5).
        def usd = Stub(Currency) { getId() >> 5L }
        def usdInWorkspace = Stub(WorkspaceCurrency) { getId() >> 55L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def form = new OnBoardingForm(amount, "PERSONAL", [], ["HOGAR"], [], [])
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], [], [])
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(new BigDecimal("1000.00"), "DEFAULT", null, "ARS")
        def form = new OnBoardingForm(amount, "PERSONAL", [new WorkspaceToAdd("Hogar", false)], [], [], [])
        def loggedUser = user(1L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [
                new WorkspaceAdded(100L, "DEFAULT"), new WorkspaceAdded(101L, "Hogar")])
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
        def amount = new OnBoardingAmount(new BigDecimal("1000.00"), "DEFAULT", "GALICIA", null)
        def form = new OnBoardingForm(amount, "ENTERPRISE", [new WorkspaceToAdd("Gastos", false)], [], [], [])
        def loggedUser = user(2L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("ENTERPRISE", loggedUser, [
                new WorkspaceAdded(100L, "DEFAULT"), new WorkspaceAdded(101L, "Gastos")])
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
        def amount = new OnBoardingAmount(null, "DEFAULT", "GALICIA", "ARS")
        def form = new OnBoardingForm(amount, "PERSONAL", [new WorkspaceToAdd("Personal", false)], [], [], [])
        def loggedUser = user(3L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [
                new WorkspaceAdded(100L, "DEFAULT"), new WorkspaceAdded(101L, "Personal")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], [], [])
        def loggedUser = user(5L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
        def amount = new OnBoardingAmount(null, null, null, null)
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], [], [])
        def loggedUser = user(6L)
        def usd = Stub(Currency) { getId() >> 1L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
        currencyAddService.getDefaultCurrency() >> usd
        workspaceCurrencyService.ensureCurrencyInWorkspace(100L, usd) >> Stub(WorkspaceCurrency) { getId() >> 900L }

        when:
        service.finish(form)

        then:
        0 * currencyAddService.addCurrency(_ as String, _ as String)
    }

    def "finish - should create and associate each currency in currenciesToAdd to the workspace"() {
        given:
        def amount = new OnBoardingAmount(null, null, null, null)
        def currencies = [new CurrencyToAdd("ARS", "Peso argentino"), new CurrencyToAdd("EUR", "Euro")]
        def form = new OnBoardingForm(amount, "PERSONAL", [], [], [], currencies)
        def loggedUser = user(7L)
        def usd = Stub(Currency) { getId() >> 1L }
        def ars = Stub(Currency) { getId() >> 2L }
        def eur = Stub(Currency) { getId() >> 3L }

        stubStartOnboarding("PERSONAL", loggedUser, [new WorkspaceAdded(100L, "DEFAULT")])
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
