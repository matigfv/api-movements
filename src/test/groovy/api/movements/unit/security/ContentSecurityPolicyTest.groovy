package api.movements.unit.security

import api.movements.shared.security.SecurityConfiguration
import spock.lang.Specification

class ContentSecurityPolicyTest extends Specification {

    def "lets the browser reach only itself and the auth server"() {
        expect:
        SecurityConfiguration.contentSecurityPolicy(issuer).contains(connect + "; frame-ancestors")

        where:
        issuer                            | connect
        "https://auth.example.com/realms/a" | "connect-src 'self' https://auth.example.com"
        ""                                | "connect-src 'self'"
    }
}
