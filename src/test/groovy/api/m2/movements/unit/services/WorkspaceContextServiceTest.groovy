package api.m2.movements.unit.services


import api.m2.movements.dto.identity.UserMe
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.application.settings.UserSettingService
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceContextService
import api.m2.movements.application.identity.WorkspaceQueryService
import api.m2.movements.shared.exception.BusinessException
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import spock.lang.Specification

class WorkspaceContextServiceTest extends Specification {

    UserSettingService userSettingService = Mock()
    UserService userService = Mock()
    WorkspaceQueryService workspaceQueryService = Mock()
    WorkspaceContextService service

    def setup() {
        service = new WorkspaceContextService(userSettingService, userService, workspaceQueryService)
    }

    def "getActiveWorkspaceId - should return workspace id when user has default configured"() {
        given:
        userService.getMe() >> buildUserMe()
        userSettingService.resolveDefaultWorkspaceId(_ as UserMe) >> Optional.of(10L)

        when:
        def result = service.getActiveWorkspaceId()

        then:
        result == 10L
    }

    def cleanup() {
        RequestContextHolder.resetRequestAttributes()
    }

    def "getActiveWorkspaceId - should use the workspace from the header after verifying membership"() {
        given:
        requestWithHeader("20")
        userService.getMe() >> buildUserMe()

        when:
        def result = service.getActiveWorkspaceId()

        then:
        1 * workspaceQueryService.verifyUserIsMemberOfWorkspace(20L, 1L)
        0 * userSettingService.resolveDefaultWorkspaceId(_)
        result == 20L
    }

    def "getActiveWorkspaceId - should reject a header workspace the user does not belong to"() {
        given:
        requestWithHeader("20")
        userService.getMe() >> buildUserMe()
        workspaceQueryService.verifyUserIsMemberOfWorkspace(20L, 1L) >> { throw new PermissionDeniedException("no") }

        when:
        service.getActiveWorkspaceId()

        then:
        thrown(PermissionDeniedException)
    }

    def "getActiveWorkspaceId - should fall back to the default when the header is blank"() {
        given:
        requestWithHeader("  ")
        userService.getMe() >> buildUserMe()
        userSettingService.resolveDefaultWorkspaceId(_ as UserMe) >> Optional.of(10L)

        when:
        def result = service.getActiveWorkspaceId()

        then:
        0 * workspaceQueryService.verifyUserIsMemberOfWorkspace(_, _)
        result == 10L
    }

    def "getActiveWorkspaceId - should throw BusinessException when the header is not a number"() {
        given:
        requestWithHeader("abc")
        userService.getMe() >> buildUserMe()

        when:
        service.getActiveWorkspaceId()

        then:
        thrown(BusinessException)
    }

    def "getActiveWritableWorkspaceId - should check write permission on the header workspace"() {
        given:
        requestWithHeader("20")
        userService.getMe() >> buildUserMe()

        when:
        def result = service.getActiveWritableWorkspaceId()

        then:
        1 * workspaceQueryService.verifyCanWrite(20L)
        result == 20L
    }

    def "getActiveWorkspaceId - should throw EntityNotFoundException when user has no default workspace"() {
        given:
        userService.getMe() >> buildUserMe()
        userSettingService.resolveDefaultWorkspaceId(_ as UserMe) >> Optional.empty()

        when:
        service.getActiveWorkspaceId()

        then:
        def ex = thrown(EntityNotFoundException)
        ex.message == "Usuario sin workspace por defecto configurado"
    }

    def "getActiveWritableWorkspaceId - should return the active workspace id after verifying the caller can write"() {
        given:
        userService.getMe() >> buildUserMe()
        userSettingService.resolveDefaultWorkspaceId(_ as UserMe) >> Optional.of(10L)

        when:
        def result = service.getActiveWritableWorkspaceId()

        then:
        1 * workspaceQueryService.verifyCanWrite(10L)
        result == 10L
    }

    def "getActiveWritableWorkspaceId - should propagate PermissionDeniedException when the caller cannot write"() {
        given:
        userService.getMe() >> buildUserMe()
        userSettingService.resolveDefaultWorkspaceId(_ as UserMe) >> Optional.of(10L)
        workspaceQueryService.verifyCanWrite(10L) >> {
            throw new PermissionDeniedException("Los miembros de solo lectura no pueden crear ni modificar recursos")
        }

        when:
        service.getActiveWritableWorkspaceId()

        then:
        thrown(PermissionDeniedException)
    }

    def "getActiveWritableWorkspaceId - should not check permissions when there is no active workspace"() {
        given:
        userService.getMe() >> buildUserMe()
        userSettingService.resolveDefaultWorkspaceId(_ as UserMe) >> Optional.empty()

        when:
        service.getActiveWritableWorkspaceId()

        then:
        thrown(EntityNotFoundException)
        0 * workspaceQueryService.verifyCanWrite(_ as Long)
    }

    private static void requestWithHeader(String value) {
        def request = new MockHttpServletRequest()
        request.addHeader(WorkspaceContextService.WORKSPACE_HEADER, value)
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request))
    }

    private static UserMe buildUserMe() {
        return UserMe.builder()
                .id(1L)
                .email("a@a.com")
                .givenName("User")
                .familyName("Test")
                .userType("ADMIN")
                .metadata(UserMe.Metadata.builder().isFirstLogin(false).hasSeenTour(true).userRole([]).build())
                .build()
    }
}
