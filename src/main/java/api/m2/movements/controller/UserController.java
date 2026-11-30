package api.m2.movements.controller;

import api.m2.movements.records.identity.UserMe;
import api.m2.movements.records.balance.PendingMonthlySummary;
import api.m2.movements.services.balance.MonthCloseService;
import api.m2.movements.services.settings.UserSettingService;
import api.m2.movements.services.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users")
@Tag(name = "Users", description = "API de usuarios")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final UserSettingService userSettingService;
    private final MonthCloseService monthCloseService;

    @Operation(
            summary = "Obtener datos del usuario autenticado",
            description = "Retorna el ID interno, email, estado de onboarding y tipo de usuario del usuario autenticado. "
                    + "Si el usuario no existe aún en la base de datos, retorna isFirstLogin=true con los demás campos en null. "
                    + "Si el usuario tiene un workspace por defecto configurado, además incluye su rol en ese workspace "
                    + "y, si corresponde, el cierre de mes pendiente (metadata.pendingMonthlySummary).",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Datos del usuario autenticado",
                            content = @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(implementation = UserMe.class)
                            )
                    )
            }
    )
    @GetMapping("/me")
    public UserMe getMe() {
        UserMe me = userService.getMe();
        return userSettingService.resolveDefaultWorkspaceId(me)
                .map(workspaceId -> this.withPendingSummary(userService.getMe(workspaceId), workspaceId, me.id()))
                .orElse(me);
    }

    private UserMe withPendingSummary(UserMe me, Long workspaceId, Long userId) {
        PendingMonthlySummary pending = monthCloseService.pendingFor(workspaceId, userId).orElse(null);
        UserMe.Metadata metadata = me.metadata();
        return new UserMe(
                me.id(), me.email(), me.givenName(), me.familyName(), me.userType(),
                new UserMe.Metadata(
                        metadata.isFirstLogin(),
                        metadata.hasSeenTour(),
                        metadata.userRole(),
                        metadata.workspaceRole(),
                        pending,
                        workspaceId));
    }
}
