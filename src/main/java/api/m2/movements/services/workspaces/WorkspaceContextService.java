package api.m2.movements.services.workspaces;

import api.m2.movements.exceptions.BusinessException;
import api.m2.movements.exceptions.EntityNotFoundException;
import api.m2.movements.records.identity.UserMe;
import api.m2.movements.services.settings.UserSettingService;
import api.m2.movements.services.user.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceContextService {

    public static final String WORKSPACE_HEADER = "X-Workspace-Id";

    private final UserSettingService userSettingService;
    private final UserService userService;
    private final WorkspaceQueryService workspaceQueryService;

    public Long getActiveWorkspaceId() {
        UserMe me = userService.getMe();
        Optional<Long> requested = requestedWorkspaceId();
        if (requested.isPresent()) {
            workspaceQueryService.verifyUserIsMemberOfWorkspace(requested.get(), me.id());
            return requested.get();
        }
        return userSettingService.resolveDefaultWorkspaceId(me)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Usuario sin workspace por defecto configurado"));
    }

    public Long getActiveWritableWorkspaceId() {
        Long workspaceId = this.getActiveWorkspaceId();
        workspaceQueryService.verifyCanWrite(workspaceId);
        return workspaceId;
    }

    private Optional<Long> requestedWorkspaceId() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return Optional.empty();
        }
        String header = attributes.getRequest().getHeader(WORKSPACE_HEADER);
        if (header == null || header.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(header.strip()));
        } catch (NumberFormatException e) {
            throw new BusinessException("El header " + WORKSPACE_HEADER + " debe ser un id numérico de workspace");
        }
    }
}
