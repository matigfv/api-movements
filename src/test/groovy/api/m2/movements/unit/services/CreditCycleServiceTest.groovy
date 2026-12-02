package api.m2.movements.unit.services

import api.m2.movements.domain.settings.UserSetting
import api.m2.movements.domain.movements.CreditCycle
import api.m2.movements.domain.settings.UserSettingKey
import api.m2.movements.infrastructure.movements.MovementRepository
import api.m2.movements.infrastructure.settings.UserSettingRepository
import api.m2.movements.application.movements.CreditCycleService
import spock.lang.Specification

class CreditCycleServiceTest extends Specification {

    UserSettingRepository userSettingRepository = Mock(UserSettingRepository)
    MovementRepository movementRepository = Mock(MovementRepository)
    CreditCycleService service = new CreditCycleService(userSettingRepository, movementRepository)

    def "cycleOf - should default to CLOSING when the user never configured it"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.CREDIT_STATEMENT_MODE) >> Optional.empty()

        expect:
        service.cycleOf(1L) == CreditCycle.CLOSING
    }

    def "cycleOf - should map the stored setting value"() {
        given:
        userSettingRepository.findByUserIdAndSettingKey(1L, UserSettingKey.CREDIT_STATEMENT_MODE) >>
                Optional.of(UserSetting.builder().settingValue(0L).build())

        expect:
        service.cycleOf(1L) == CreditCycle.ONE_MONTH
    }

    def "applyToExistingMovements - should update every movement of the owner"() {
        when:
        service.applyToExistingMovements(1L, CreditCycle.ONE_MONTH)

        then:
        1 * movementRepository.updateCreditCycleByOwner(1L, CreditCycle.ONE_MONTH) >> 3
    }
}
