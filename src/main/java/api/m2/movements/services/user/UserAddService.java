package api.m2.movements.services.user;

import api.m2.movements.clients.identity.IdentityGateway;
import api.m2.movements.records.identity.UserToAdd;
import api.m2.movements.enums.UserType;
import api.m2.movements.exceptions.PermissionDeniedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserAddService {

    private static final String EMAIL_CLAIM = "email";
    private static final String GIVEN_NAME_CLAIM = "given_name";
    private static final String FAMILY_NAME_CLAIM = "family_name";

    private final IdentityGateway identityGateway;

    /**
     * Arma el payload de alta de usuario a partir del JWT autenticado, sin llamar todavía a
     * identity — lo usa {@code OnboardingService.finish()} para combinarlo con la creación de
     * workspaces en una sola llamada atómica ({@link IdentityGateway#startOnboarding}).
     */
    public UserToAdd buildUserToAdd(String userType) {
        var auth = SecurityContextHolder.getContext().getAuthentication();

        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            throw new PermissionDeniedException("Usuario no autenticado");
        }

        var jwt = jwtAuth.getToken();
        String email = jwt.getClaimAsString(EMAIL_CLAIM);
        String givenName = jwt.getClaimAsString(GIVEN_NAME_CLAIM);
        String familyName = jwt.getClaimAsString(FAMILY_NAME_CLAIM);

        return UserToAdd.builder()
                .email(email)
                .givenName(givenName)
                .familyName(familyName)
                .isFirstLogin(true)
                .userType(UserType.valueOf(userType))
                .build();
    }

    @Transactional
    public void changeUserFirstLoginStatus(Long userId) {
        identityGateway.changeUserFirstLoginStatus(userId);
    }
}
