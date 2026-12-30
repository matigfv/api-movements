package api.m2.movements.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt.auth.converter")
public record JwtConverterProperties(String principleAttribute, String rolesClaim) {
}
