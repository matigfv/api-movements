package api.movements.dto.identity;

import lombok.Builder;
import org.apache.commons.lang3.StringUtils;

@Builder
public record TokenSettings(String issuerUrl, String jwksUrl, String rolesClaim) {

    public boolean configured() {
        return StringUtils.isNotEmpty(issuerUrl) || StringUtils.isNotEmpty(jwksUrl);
    }
}
