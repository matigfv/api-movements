package api.m2.movements.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "spring.security.oauth2.resourceserver.jwt")
public record JwtProperties(String issuerUri, String jwkSetUri, String expectedIssuer) {
}
