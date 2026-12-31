package api.movements.shared.security;

import api.movements.dto.identity.TokenSettings;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OidcJwtDecoder implements JwtDecoder {

    private final OidcSettingsProvider provider;
    private volatile Built built;

    @Builder
    private record Built(TokenSettings source, JwtDecoder decoder) {
    }

    @Override
    public Jwt decode(String token) {
        var settings = provider.tokenSettings();
        if (!settings.configured()) {
            throw new BadJwtException("OIDC is not configured");
        }
        var current = built;
        if (current == null || !current.source().equals(settings)) {
            current = Built.builder()
                    .source(settings)
                    .decoder(build(settings))
                    .build();
            built = current;
        }
        return current.decoder().decode(token);
    }

    private static JwtDecoder build(TokenSettings settings) {
        var builder = StringUtils.isEmpty(settings.jwksUrl())
                ? NimbusJwtDecoder.withIssuerLocation(settings.issuerUrl())
                : NimbusJwtDecoder.withJwkSetUri(settings.jwksUrl());
        var decoder = builder.jwsAlgorithm(SignatureAlgorithm.RS256).build();
        if (StringUtils.isNotEmpty(settings.issuerUrl())) {
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(settings.issuerUrl()));
        }
        return decoder;
    }
}
