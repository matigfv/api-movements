package api.m2.movements.application.identity;

import api.m2.movements.infrastructure.identity.IdentityClient;
import api.m2.movements.dto.identity.AcceptRejectInvitationDTO;
import api.m2.movements.dto.identity.WorkspaceSendInvitationDTO;
import api.m2.movements.shared.config.CacheConfiguration;
import api.m2.movements.shared.exception.EntityNotFoundException;
import api.m2.movements.shared.exception.PermissionDeniedException;
import api.m2.movements.shared.exception.ServiceException;
import api.m2.movements.dto.identity.WorkspaceInvitationDTO;
import api.m2.movements.dto.identity.WorkspaceSentInvitationDTO;
import api.m2.movements.dto.identity.WorkspaceMemberDTO;
import api.m2.movements.domain.identity.WorkspaceRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceQueryService {
    private final IdentityClient identityClient;
    private final UserService userService;

    public List<WorkspaceMemberDTO> getWorkspaces() {
        return identityClient.getWorkspaces();
    }

    @Cacheable(cacheNames = CacheConfiguration.IDENTITY_CACHE, key = "'membership:' + #workspaceId + ':' + #userId")
    public void verifyUserIsMemberOfWorkspace(Long workspaceId, Long userId) {
        try {
            identityClient.verifyMembership(workspaceId, userId);
        } catch (RestClientResponseException e) {
            throw new PermissionDeniedException("No tienes permiso para operar sobre este recurso");
        }
    }

    public void verifyCanWrite(Long workspaceId) {
        WorkspaceRole role = userService.getMe(workspaceId).metadata().workspaceRole();

        if (role == null) {
            throw new PermissionDeniedException("No tienes permiso para operar sobre este recurso");
        }
        if (role == WorkspaceRole.READ_ONLY) {
            throw new PermissionDeniedException("Los miembros de solo lectura no pueden crear ni modificar recursos");
        }
    }

    public List<WorkspaceInvitationDTO> getMyInvitations() {
        return identityClient.getInvitations();
    }

    @Cacheable(cacheNames = CacheConfiguration.NAMES_CACHE, key = "'workspace:' + #workspaceId", unless = "#result == null")
    public String findWorkspaceNameById(Long workspaceId) {
        try {
            return identityClient.getWorkspaces().stream()
                    .filter(workspace -> workspaceId.equals(workspace.workspaceId()))
                    .map(WorkspaceMemberDTO::workspaceName)
                    .findFirst()
                    .orElseThrow(() -> new EntityNotFoundException("Workspace no encontrado: " + workspaceId));
        } catch (ResourceAccessException | ServiceException e) {
            log.warn("No se pudo resolver el nombre del workspace {} contra api-identity: {}",
                    workspaceId, e.getMessage());
            return null;
        }
    }

    public void sendInvitation(Long workspaceId, @Valid WorkspaceSendInvitationDTO body) {
        identityClient.sendInvitation(workspaceId, body);
    }

    public void acceptRejectInvitation(@Valid AcceptRejectInvitationDTO body) {
        identityClient.acceptRejectInvitation(body);
    }

    public List<WorkspaceSentInvitationDTO> getSentInvitations() {
        return identityClient.getSentInvitations();
    }

    public void cancelInvitation(Long invitationId) {
        identityClient.cancelInvitation(invitationId);
    }
}
