package api.m2.movements.unit.services

import api.m2.movements.dto.identity.SetDefaultWorkspaceRequest
import api.m2.movements.infrastructure.identity.IdentityClient
import api.m2.movements.domain.banks.Bank
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.shared.exception.ServiceException

import api.m2.movements.domain.settings.UserSetting
import api.m2.movements.domain.movements.CreditCycle
import api.m2.movements.shared.exception.BusinessException
import api.m2.movements.domain.settings.UserSettingKey
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.domain.banks.BankRepository
import api.m2.movements.domain.settings.UserSettingRepository
import api.m2.movements.application.movements.CreditCycleService
import api.m2.movements.application.settings.UserSettingService
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.application.identity.UserService
import spock.lang.Specification

class UserSettingServiceTest extends Specification {

    UserSettingRepository userSettingRepository = Mock(UserSettingRepository)
    UserService userService = Mock(UserService)
    BankRepository bankRepository = Mock(BankRepository)
    IdentityClient identityClient = Mock(IdentityClient)
    CreditCycleService creditCycleService = Mock(CreditCycleService)

    UserSettingService service

    def setup() {
        service = new UserSettingService(userSettingRepository, userService, bankRepository, identityClient, creditCycleService)
    }

    def userMeWithDefault(Long id, Long defaultWorkspaceId) {
        return UserMe.builder()
                .id(id)
                .email("user@test.com")
                .givenName("User")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder()
                        .isFirstLogin(false)
                        .hasSeenTour(true)
                        .userRole([])
                        .defaultWorkspaceId(defaultWorkspaceId)
                        .build())
                .build()
    }

    def localDefault(Long value) {
        return Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_WORKSPACE
            getSettingValue() >> value
        }
    }

    def "resolveDefaultWorkspaceId - should return the default stored in identity without touching local storage"() {
        when:
        def result = service.resolveDefaultWorkspaceId(userMeWithDefault(1L, 10L))

        then:
        result == Optional.of(10L)
        0 * userSettingRepository._
        0 * identityClient._
    }

    def "resolveDefaultWorkspaceId - should migrate the local default to identity and evict the cached me when identity has none"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.of(localDefault(7L))

        when:
        def result = service.resolveDefaultWorkspaceId(userMeWithDefault(1L, null))

        then:
        result == Optional.of(7L)
        1 * identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(7L).build())
        1 * userService.evictMe()
    }

    def "resolveDefaultWorkspaceId - should fall back to the local default when the migration PUT fails"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.of(localDefault(7L))
        identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(7L).build()) >> { throw new ServiceException("identity down") }

        when:
        def result = service.resolveDefaultWorkspaceId(userMeWithDefault(1L, null))

        then:
        noExceptionThrown()
        result == Optional.of(7L)
        0 * userService.evictMe()
    }

    def "resolveDefaultWorkspaceId - should be empty and not call identity when neither side has a default"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.empty()

        when:
        def result = service.resolveDefaultWorkspaceId(userMeWithDefault(1L, null))

        then:
        result.isEmpty()
        0 * identityClient._
    }

    def "resolveDefaultWorkspaceId - should tolerate a me without metadata"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.empty()

        when:
        def result = service.resolveDefaultWorkspaceId(UserMe.builder().id(1L).email("a@b.com").givenName("A").userType("PERSONAL").build())

        then:
        result.isEmpty()
    }

    def "getByKey - should read DEFAULT_WORKSPACE from identity"() {
        given:
        userService.getMe() >> userMeWithDefault(1L, 10L)

        when:
        def result = service.getByKey(UserSettingKey.DEFAULT_WORKSPACE)

        then:
        result.key() == UserSettingKey.DEFAULT_WORKSPACE
        result.value() == 10L
        0 * userSettingRepository._
    }

    def "getByKey - should migrate and return the local DEFAULT_WORKSPACE when identity has none"() {
        given:
        userService.getMe() >> userMeWithDefault(1L, null)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.of(localDefault(7L))

        when:
        def result = service.getByKey(UserSettingKey.DEFAULT_WORKSPACE)

        then:
        result.value() == 7L
        1 * identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(7L).build())
    }

    def "getByKey - should throw EntityNotFoundException when DEFAULT_WORKSPACE is set nowhere"() {
        given:
        userService.getMe() >> userMeWithDefault(1L, null)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.empty()

        when:
        service.getByKey(UserSettingKey.DEFAULT_WORKSPACE)

        then:
        thrown(EntityNotFoundException)
    }

    def "upsert - should set DEFAULT_WORKSPACE in identity first, evict the cached me, then keep the local row in sync"() {
        given:
        def calls = []
        userService.getMe() >> userMeWithDefault(1L, null)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.empty()
        identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(20L).build()) >> { calls << "identity" }
        userService.evictMe() >> { calls << "evict" }
        userSettingRepository.saveAndFlush(_ as UserSetting) >> { calls << "save"; localDefault(20L) }

        when:
        def result = service.upsert(UserSettingKey.DEFAULT_WORKSPACE, 20L)

        then:
        result.value() == 20L
        calls == ["identity", "evict", "save"]
    }

    def "upsert - should propagate identity's rejection and store nothing locally"() {
        given:
        userService.getMe() >> userMeWithDefault(1L, null)
        identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(20L).build()) >> { throw new PermissionDeniedException("not a member") }

        when:
        service.upsert(UserSettingKey.DEFAULT_WORKSPACE, 20L)

        then:
        thrown(PermissionDeniedException)
        0 * userService.evictMe()
        0 * userSettingRepository.saveAndFlush(_)
    }

    def "upsert - should not call identity for keys other than DEFAULT_WORKSPACE"() {
        given:
        userService.getMe() >> userMeWithDefault(1L, null)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.empty()
        userSettingRepository.saveAndFlush(_ as UserSetting) >> Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_BANK
            getSettingValue() >> 5L
        }

        when:
        service.upsert(UserSettingKey.DEFAULT_BANK, 5L)

        then:
        0 * identityClient._
        0 * userService.evictMe()
    }

    def "pushDefaultToIdentity - should swallow a failure so onboarding keeps working"() {
        given:
        identityClient.setDefaultWorkspace(SetDefaultWorkspaceRequest.builder().workspaceId(7L).build()) >> { throw new ServiceException("identity down") }

        when:
        service.pushDefaultToIdentity(7L)

        then:
        noExceptionThrown()
        0 * userService.evictMe()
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

    def "getAll - should return all settings for authenticated user"() {
        given:
        def setting1 = Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_BANK
            getSettingValue() >> 10L
        }
        def setting2 = Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_WORKSPACE
            getSettingValue() >> 20L
        }

        userService.getMe() >> userMe(1L)
        userSettingRepository.findAllByUserId(1L) >> [setting1, setting2]

        when:
        def result = service.getAll()

        then:
        result.size() == 2
        result[0].key() == UserSettingKey.DEFAULT_BANK
        result[0].value() == 10L
        result[1].key() == UserSettingKey.DEFAULT_WORKSPACE
        result[1].value() == 20L
    }

    def "getAll - should return empty list when user has no settings"() {
        given:
        userService.getMe() >> userMe(1L)
        userSettingRepository.findAllByUserId(1L) >> []

        when:
        def result = service.getAll()

        then:
        result.isEmpty()
    }

    def "getByKey - should return setting when found"() {
        given:
        def setting = Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_BANK
            getSettingValue() >> 42L
        }

        userService.getMe() >> userMe(1L)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.of(setting)

        when:
        def result = service.getByKey(UserSettingKey.DEFAULT_BANK)

        then:
        result.key() == UserSettingKey.DEFAULT_BANK
        result.value() == 42L
    }

    def "getByKey - should throw EntityNotFoundException when setting not found"() {
        given:
        userService.getMe() >> userMe(1L)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_CURRENCY) >> Optional.empty()

        when:
        service.getByKey(UserSettingKey.DEFAULT_CURRENCY)

        then:
        def ex = thrown(EntityNotFoundException)
        ex.message.contains("DEFAULT_CURRENCY")
    }

    def "upsert - should create new setting when not exists"() {
        given:
        userService.getMe() >> userMe(1L)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.empty()

        def savedSetting = Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_BANK
            getSettingValue() >> 99L
        }
        userSettingRepository.saveAndFlush(_ as UserSetting) >> savedSetting

        when:
        def result = service.upsert(UserSettingKey.DEFAULT_BANK, 99L)

        then:
        result.key() == UserSettingKey.DEFAULT_BANK
        result.value() == 99L
    }

    def "upsert - should update existing setting"() {
        given:
        def existingSetting = UserSetting.builder().build()
        existingSetting.setSettingKey(UserSettingKey.DEFAULT_BANK)
        existingSetting.setSettingValue(10L)

        userService.getMe() >> userMe(1L)
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.of(existingSetting)

        def savedSetting = Stub(UserSetting) {
            getSettingKey() >> UserSettingKey.DEFAULT_BANK
            getSettingValue() >> 50L
        }
        userSettingRepository.saveAndFlush(_ as UserSetting) >> savedSetting

        when:
        def result = service.upsert(UserSettingKey.DEFAULT_BANK, 50L)

        then:
        result.value() == 50L
    }

    def "upsertForUser - should upsert setting for given user"() {
        when:
        service.upsertForUser(5L, UserSettingKey.DEFAULT_WORKSPACE, 100L)

        then:
        1 * userSettingRepository.upsertSetting(5L, UserSettingKey.DEFAULT_WORKSPACE.name(), 100L)
    }

    def "getDefaultBank - should return bank when setting exists"() {
        given:
        def setting = Stub(UserSetting) { getSettingValue() >> 7L }
        def bank = Stub(Bank) { getId() >> 7L }

        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.of(setting)
        bankRepository.findById(7L) >> Optional.of(bank)

        when:
        def result = service.getDefaultBank(1L)

        then:
        result.isPresent()
        result.get().id == 7L
    }

    def "getDefaultBank - should return empty when setting not found"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.empty()

        when:
        def result = service.getDefaultBank(1L)

        then:
        result.isEmpty()
    }

    def "getDefaultBank - should return empty when bank not found"() {
        given:
        def setting = Stub(UserSetting) { getSettingValue() >> 999L }

        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK) >> Optional.of(setting)
        bankRepository.findById(999L) >> Optional.empty()

        when:
        def result = service.getDefaultBank(1L)

        then:
        result.isEmpty()
    }

    def "getDefaultWorkspaceId - should return workspace id when setting exists"() {
        given:
        def setting = Stub(UserSetting) { getSettingValue() >> 123L }

        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.of(setting)

        when:
        def result = service.getDefaultWorkspaceId(1L)

        then:
        result.isPresent()
        result.get() == 123L
    }

    def "getDefaultWorkspaceId - should return empty when setting not found"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_WORKSPACE) >> Optional.empty()

        when:
        def result = service.getDefaultWorkspaceId(1L)

        then:
        result.isEmpty()
    }

    def "deleteByKey - should delete setting for authenticated user"() {
        given:
        userService.getMe() >> userMe(1L)

        when:
        service.deleteByKey(UserSettingKey.DEFAULT_BANK)

        then:
        1 * userSettingRepository.deleteByUserIdAndSettingKey(1L, UserSettingKey.DEFAULT_BANK)
    }

    def "deleteByKeyForUser - should delete setting for the given user, not the authenticated one"() {
        when:
        service.deleteByKeyForUser(9L, UserSettingKey.DEFAULT_WORKSPACE)

        then:
        1 * userSettingRepository.deleteByUserIdAndSettingKey(9L, UserSettingKey.DEFAULT_WORKSPACE)
        0 * userService.getMe()
    }

    def "getUsersWithAutoIncomeEnabled - should delegate to repository"() {
        given:
        userSettingRepository.findUserIdsWithSettingEnabled(UserSettingKey.AUTO_INCOME_ENABLED) >> [1L]

        when:
        def result = service.getUsersWithAutoIncomeEnabled()

        then:
        result.size() == 1
    }

    def "upsert - CREDIT_STATEMENT_MODE should save the setting and re-apply the cycle to the user's existing movements"() {
        given:
        userService.getMe() >> userMeWithDefault(5L, null)
        userSettingRepository.findByUserIdAndSettingKey(5L, UserSettingKey.CREDIT_STATEMENT_MODE) >> Optional.empty()
        userSettingRepository.saveAndFlush(_ as UserSetting) >> { args -> args[0] }

        when:
        service.upsert(UserSettingKey.CREDIT_STATEMENT_MODE, 0L)

        then:
        1 * creditCycleService.applyToExistingMovements(5L, CreditCycle.ONE_MONTH)
    }

    def "upsert - CREDIT_STATEMENT_MODE should reject an invalid value before saving anything"() {
        given:
        userService.getMe() >> userMeWithDefault(5L, null)

        when:
        service.upsert(UserSettingKey.CREDIT_STATEMENT_MODE, 7L)

        then:
        thrown(BusinessException)
        0 * userSettingRepository.saveAndFlush(_ as UserSetting)
        0 * creditCycleService.applyToExistingMovements(_ as Long, _ as CreditCycle)
    }
}
