package api.m2.movements.unit.services

import api.m2.movements.domain.identity.WorkspaceRole
import api.m2.movements.dto.balance.PendingMonthlySummary
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.application.balance.MonthCloseService
import api.m2.movements.application.settings.UserSettingService
import api.m2.movements.application.identity.UserProfileService
import api.m2.movements.application.identity.UserService
import spock.lang.Specification

class UserProfileServiceTest extends Specification {

    UserService userService = Mock(UserService)
    UserSettingService userSettingService = Mock(UserSettingService)
    MonthCloseService monthCloseService = Mock(MonthCloseService)
    UserProfileService service = new UserProfileService(userService, userSettingService, monthCloseService)

    def me(WorkspaceRole role = null) {
        return UserMe.builder()
                .id(1L)
                .email("a@b.com")
                .givenName("Ana")
                .familyName("Perez")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder()
                        .isFirstLogin(false)
                        .hasSeenTour(true)
                        .userRole(["ROLE_ADMIN"])
                        .workspaceRole(role)
                        .build())
                .build()
    }

    def "getMe - should return the plain user when there is no default workspace"() {
        given:
        def plain = me()
        userService.getMe() >> plain
        userSettingService.resolveDefaultWorkspaceId(plain) >> Optional.empty()

        expect:
        service.getMe().is(plain)
    }

    def "getMe - should add the workspace role, default workspace id and pending month close"() {
        given:
        def plain = me()
        def pending = Stub(PendingMonthlySummary)
        userService.getMe() >> plain
        userSettingService.resolveDefaultWorkspaceId(plain) >> Optional.of(7L)
        userService.getMe(7L) >> me(WorkspaceRole.OWNER)
        monthCloseService.pendingFor(7L, 1L) >> Optional.of(pending)

        when:
        def result = service.getMe()

        then:
        result.email() == "a@b.com"
        result.metadata().workspaceRole() == WorkspaceRole.OWNER
        result.metadata().defaultWorkspaceId() == 7L
        result.metadata().pendingMonthlySummary().is(pending)
        result.metadata().hasSeenTour()
        result.metadata().userRole() == ["ROLE_ADMIN"]
    }

    def "getMe - should leave pendingMonthlySummary null when nothing is pending"() {
        given:
        def plain = me()
        userService.getMe() >> plain
        userSettingService.resolveDefaultWorkspaceId(plain) >> Optional.of(7L)
        userService.getMe(7L) >> me(WorkspaceRole.OWNER)
        monthCloseService.pendingFor(7L, 1L) >> Optional.empty()

        expect:
        service.getMe().metadata().pendingMonthlySummary() == null
    }
}
