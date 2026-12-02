package api.m2.movements.unit.services

import api.m2.movements.domain.banks.Bank

import api.m2.movements.domain.banks.UserBank
import api.m2.movements.application.banks.BankMapper
import api.m2.movements.infrastructure.banks.UserBankRepository
import api.m2.movements.application.banks.BankQueryService
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.application.identity.UserService
import org.mapstruct.factory.Mappers
import spock.lang.Specification

class BankQueryServiceTest extends Specification {

    UserBankRepository userBankRepository = Mock(UserBankRepository)
    UserService userService = Mock(UserService)
    BankMapper bankMapper = Mappers.getMapper(BankMapper)

    BankQueryService service

    def setup() {
        service = new BankQueryService(userBankRepository, userService, bankMapper)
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

    def "getAllBanks - should return only banks associated with the authenticated user"() {
        given:
        def bank = Bank.builder().id(10L).description("GALICIA").build()
        def userBank = Stub(UserBank) { getBank() >> bank }

        userService.getMe() >> userMe(1L)
        userBankRepository.findByUserId(1L) >> [userBank]

        when:
        def result = service.getAllBanks()

        then:
        result.size() == 1
        result[0].description() == "GALICIA"
    }

    def "getAllBanks - should return empty list when user has no banks"() {
        given:
        userService.getMe() >> userMe(1L)
        userBankRepository.findByUserId(1L) >> []

        when:
        def result = service.getAllBanks()

        then:
        result.isEmpty()
    }
}
