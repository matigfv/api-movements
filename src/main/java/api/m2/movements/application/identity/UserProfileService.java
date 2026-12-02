package api.m2.movements.application.identity;

import api.m2.movements.dto.identity.UserMe;
import api.m2.movements.application.balance.MonthCloseService;
import api.m2.movements.application.settings.UserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserService userService;
    private final UserSettingService userSettingService;
    private final MonthCloseService monthCloseService;

    public UserMe getMe() {
        UserMe me = userService.getMe();
        return userSettingService.resolveDefaultWorkspaceId(me)
                .map(workspaceId -> this.withWorkspaceContext(userService.getMe(workspaceId), workspaceId, me.id()))
                .orElse(me);
    }

    private UserMe withWorkspaceContext(UserMe me, Long workspaceId, Long userId) {
        var pending = monthCloseService.pendingFor(workspaceId, userId).orElse(null);
        return me.withMetadata(me.metadata()
                .withPendingMonthlySummary(pending)
                .withDefaultWorkspaceId(workspaceId));
    }
}
