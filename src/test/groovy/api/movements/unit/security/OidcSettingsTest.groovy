package api.movements.unit.security

import api.movements.shared.config.JwtConverterProperties
import api.movements.shared.security.JwtAuthenticationConverter
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import spock.lang.Specification

class OidcSettingsTest extends Specification {

    def "reads roles from the configured claim: #claim"() {
        given:
        def provider = Stub(api.movements.shared.security.OidcSettingsProvider) {
            tokenSettings() >> api.movements.dto.identity.TokenSettings.builder().issuerUrl("").jwksUrl("").rolesClaim(claim).build()
        }
        def converter = new JwtAuthenticationConverter(JwtConverterProperties.builder()
                .principleAttribute("email")
                .build(), provider)
        def jwt = Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .claim("email", "u@test.com")
                .claim(name, value)
                .build()

        expect:
        converter.convert(jwt).authorities.contains(new SimpleGrantedAuthority("ROLE_FAMILY"))

        where:
        claim                  | name                  | value
        "realm_access.roles"   | "realm_access"        | [roles: ["ROLE_FAMILY", "other"]]
        "groups"               | "groups"              | ["ROLE_FAMILY"]
        "https://keep/roles"   | "https://keep/roles"  | ["ROLE_FAMILY"]
    }
}
