package api.m2.movements.unit.services

import api.m2.movements.infrastructure.identity.IdentityGateway
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.domain.identity.InvitationStatus
import api.m2.movements.domain.identity.WorkspaceRole
import api.m2.movements.dto.identity.WorkspaceMemberDTO
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.shared.exception.ServiceException
import api.m2.movements.dto.identity.WorkspaceInvitationDTO
import api.m2.movements.dto.identity.WorkspaceSentInvitationDTO
import api.m2.movements.application.identity.UserService
import api.m2.movements.application.identity.WorkspaceQueryService
import org.springframework.http.HttpStatus
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import spock.lang.Specification

class WorkspaceQueryServiceTest extends Specification {

    IdentityGateway identityGateway = Mock(IdentityGateway)
    UserService userService = Mock(UserService)

    WorkspaceQueryService service

    def setup() {
        service = new WorkspaceQueryService(identityGateway, userService)
    }

    def userMe(WorkspaceRole role) {
        return UserMe.builder()
                .id(1L)
                .email("a@test.com")
                .givenName("A")
                .familyName("A")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder()
                        .isFirstLogin(false)
                        .hasSeenTour(true)
                        .userRole([])
                        .workspaceRole(role)
                        .build())
                .build()
    }

    def "findWorkspaceNameById - should return the name of the workspace"() {
        given:
        identityGateway.getWorkspaces() >> [
                WorkspaceMemberDTO.builder()
                        .id(1L)
                        .workspaceId(20L)
                        .workspaceName("Otro")
                        .metadata(WorkspaceMemberDTO.Metadata.builder()
                                .memberDetails([])
                                .role(WorkspaceRole.OWNER)
                                .isDefault(false)
                                .build())
                        .build(),
                WorkspaceMemberDTO.builder()
                        .id(2L)
                        .workspaceId(10L)
                        .workspaceName("Familia")
                        .metadata(WorkspaceMemberDTO.Metadata.builder()
                                .memberDetails([])
                                .role(WorkspaceRole.OWNER)
                                .isDefault(true)
                                .build())
                        .build()
        ]

        expect:
        service.findWorkspaceNameById(10L) == "Familia"
    }

    def "findWorkspaceNameById - should return null instead of failing when api-identity is unreachable"() {
        given:
        identityGateway.getWorkspaces() >> { throw new ResourceAccessException("read timed out") }

        expect:
        service.findWorkspaceNameById(10L) == null
    }

    def "findWorkspaceNameById - should return null instead of failing on a server error from api-identity"() {
        given:
        identityGateway.getWorkspaces() >> { throw new ServiceException("api-identity caido") }

        expect:
        service.findWorkspaceNameById(10L) == null
    }

    def "findWorkspaceNameById - should still fail when the workspace is not one of the caller's"() {
        given:
        identityGateway.getWorkspaces() >> []

        when:
        service.findWorkspaceNameById(10L)

        then:
        thrown(EntityNotFoundException)
    }

    def "verifyCanWrite - should not throw when caller is at least COLLABORATOR"() {
        given:
        userService.getMe(1L) >> userMe(WorkspaceRole.COLLABORATOR)

        when:
        service.verifyCanWrite(1L)

        then:
        noExceptionThrown()
    }

    def "verifyCanWrite - should throw PermissionDeniedException when caller is READ_ONLY"() {
        given:
        userService.getMe(1L) >> userMe(WorkspaceRole.READ_ONLY)

        when:
        service.verifyCanWrite(1L)

        then:
        thrown(PermissionDeniedException)
    }

    def "verifyCanWrite - should throw PermissionDeniedException when caller is not a member"() {
        given:
        userService.getMe(1L) >> userMe(null)

        when:
        service.verifyCanWrite(1L)

        then:
        thrown(PermissionDeniedException)
    }

    def "verifyUserIsMemberOfWorkspace - should not throw when IdentityGateway confirms membership"() {
        given:
        identityGateway.verifyMembership(1L, 42L) >> {}

        when:
        service.verifyUserIsMemberOfWorkspace(1L, 42L)

        then:
        noExceptionThrown()
    }

    def "verifyUserIsMemberOfWorkspace - should throw PermissionDeniedException when IdentityGateway rejects membership"() {
        given:
        identityGateway.verifyMembership(1L, 99L) >> {
            throw HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", null, null, null)
        }

        when:
        service.verifyUserIsMemberOfWorkspace(1L, 99L)

        then:
        thrown(PermissionDeniedException)
    }

    def "getMyInvitations - should delegate to IdentityGateway"() {
        given:
        def now = java.time.LocalDateTime.now()
        def expected = [WorkspaceInvitationDTO.builder()
                .id(1L)
                .workspaceId(10L)
                .workspaceName("Hogar")
                .invitedByEmail("owner@test.com")
                .status(InvitationStatus.PENDING)
                .role(WorkspaceRole.COLLABORATOR)
                .createdAt(now)
                .build()]
        identityGateway.getInvitations() >> expected

        when:
        def result = service.getMyInvitations()

        then:
        result == expected
    }

    def "getSentInvitations - should delegate to IdentityGateway"() {
        given:
        def now = java.time.LocalDateTime.now()
        def expected = [WorkspaceSentInvitationDTO.builder()
                .id(1L)
                .workspaceId(10L)
                .workspaceName("Hogar")
                .invitedUserEmail("invited@test.com")
                .status(InvitationStatus.PENDING)
                .role(WorkspaceRole.COLLABORATOR)
                .createdAt(now)
                .build()]
        identityGateway.getSentInvitations() >> expected

        when:
        def result = service.getSentInvitations()

        then:
        result == expected
    }

    def "cancelInvitation - should delegate to IdentityGateway"() {
        when:
        service.cancelInvitation(5L)

        then:
        1 * identityGateway.cancelInvitation(5L)
    }
}
