package api.movements.dto.identity;

import lombok.Builder;
@Builder
public record OidcClientDTO(String issuerUrl, String clientId, String scope, String rolesClaim) {
}
