package api.m2.movements.services.workspaces;

import api.m2.movements.clients.identity.IdentityGateway;
import api.m2.movements.enums.UserSettingKey;
import api.m2.movements.exceptions.BusinessException;
import api.m2.movements.records.identity.AddWorkspaceRecord;
import api.m2.movements.services.settings.UserSettingService;
import api.m2.movements.services.user.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceAddService {
    private final UserService userService;
    private final UserSettingService userSettingService;
    private final IdentityGateway identityGateway;
    private final IdentityCacheInvalidator identityCacheInvalidator;

    @Transactional
    public void createWorkspace(AddWorkspaceRecord addWorkspaceRecord) {
        if (StringUtils.isAllBlank(addWorkspaceRecord.description())) {
            throw new BusinessException("La descripción del workspace no puede estar vacía");
        }
        identityGateway.createWorkspaces(List.of(addWorkspaceRecord));
    }

    @Transactional
    public void leaveWorkspace(Long workspaceId) {
        Long userId = userService.getMe().id();

        identityGateway.leaveWorkspace(workspaceId);
        identityCacheInvalidator.invalidateAuthorization();

        userSettingService.getDefaultWorkspaceId(userId)
                .filter(workspaceId::equals)
                .ifPresent(id -> userSettingService.deleteByKey(UserSettingKey.DEFAULT_WORKSPACE));

        log.info("Workspace {} has been removed", workspaceId);
    }

    public void removeMember(Long workspaceId, Long targetUserId) {
        identityGateway.removeMember(workspaceId, targetUserId);
        identityCacheInvalidator.invalidateAuthorization();

        // Igual que leaveWorkspace: si el workspace del que se lo echó era el default del
        // usuario removido, no lo dejamos apuntando a un workspace al que ya no pertenece.
        userSettingService.getDefaultWorkspaceId(targetUserId)
                .filter(workspaceId::equals)
                .ifPresent(id -> userSettingService.deleteByKeyForUser(targetUserId, UserSettingKey.DEFAULT_WORKSPACE));

        log.info("Member {} removed from workspace {}", targetUserId, workspaceId);
    }
}
