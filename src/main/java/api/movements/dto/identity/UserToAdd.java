package api.movements.dto.identity;

import api.movements.domain.identity.UserType;
import lombok.Builder;

@Builder
public record UserToAdd(Long id, String email, String givenName, String familyName, boolean isFirstLogin, UserType userType) {
}
