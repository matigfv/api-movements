package api.movements.dto.identity;

import lombok.Builder;
import java.util.Map;

@Builder
public record OidcSettingsDTO(String issuerUrl, String jwksUrl, String rolesClaim, String scope, Map<String, String> clients) {
}
