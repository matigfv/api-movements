package api.m2.movements.unit.security

import api.m2.movements.shared.config.JwtConverterProperties
import api.m2.movements.shared.security.JwtAuthenticationConverter
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import spock.lang.Specification

class OidcSettingsTest extends Specification {

    def "reads roles from the configured claim: #claim"() {
        given:
        def converter = new JwtAuthenticationConverter(new JwtConverterProperties("email", claim))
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
