package api.m2.movements.integration

import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.application.identity.IdentityCacheInvalidator
import api.m2.movements.application.identity.WorkspaceQueryService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

import java.time.Instant
import java.util.concurrent.ThreadLocalRandom

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor

import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching
import static com.github.tomakehurst.wiremock.client.WireMock.verify
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class IdentityCacheIntegrationTest extends BaseControllerIntegrationTest {

    @Autowired
    WorkspaceQueryService workspaceQueryService

    @Autowired
    IdentityCacheInvalidator identityCacheInvalidator

    def "GET /v1/users/me - only hits api-identity once across repeated calls"() {
        when:
        mockMvc.perform(get("/v1/users/me").with(jwtAuth())).andExpect(status().isOk())
        mockMvc.perform(get("/v1/users/me").with(jwtAuth())).andExpect(status().isOk())
        mockMvc.perform(get("/v1/users/me").with(jwtAuth())).andExpect(status().isOk())

        then:
        verify(2, getRequestedFor(urlPathEqualTo("/v1/users/me")))
    }

    def "verifyUserIsMemberOfWorkspace - a granted membership is cached, so it's only verified against api-identity once"() {
        given:
        def jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("550e8400-e29b-41d4-a716-446655440000")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("email", TEST_USER_EMAIL)
                .claim("realm_access", [roles: ["ROLE_ADMIN"]])
                .build()
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, [new SimpleGrantedAuthority("ROLE_ADMIN")], TEST_USER_EMAIL))

        when:
        3.times { workspaceQueryService.verifyUserIsMemberOfWorkspace(testWorkspaceId, testUserId) }

        then:
        verify(1, getRequestedFor(urlPathMatching("/v1/workspaces/${testWorkspaceId}/members/${testUserId}")))

        cleanup:
        SecurityContextHolder.clearContext()
    }

    def "invalidateAuthorization - a removed member is re-verified and rejected instead of passing on the cached membership"() {
        given:
        def jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("550e8400-e29b-41d4-a716-446655440000")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("email", TEST_USER_EMAIL)
                .claim("realm_access", [roles: ["ROLE_ADMIN"]])
                .build()
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, [new SimpleGrantedAuthority("ROLE_ADMIN")], TEST_USER_EMAIL))
        def workspaceId = ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_000_000_000L)
        def userId = ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_000_000_000L)
        def membershipPath = "/v1/workspaces/${workspaceId}/members/${userId}".toString()

        when: "es miembro (el stub por defecto de la clase base responde 200) y queda cacheado"
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId)
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlPathEqualTo(membershipPath)).willReturn(aResponse().withStatus(403)))
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId)
        identityCacheInvalidator.invalidateAuthorization()
        workspaceQueryService.verifyUserIsMemberOfWorkspace(workspaceId, userId)

        then:
        thrown(PermissionDeniedException)

        cleanup:
        SecurityContextHolder.clearContext()
    }
}
