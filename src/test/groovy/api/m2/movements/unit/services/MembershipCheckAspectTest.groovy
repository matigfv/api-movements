package api.m2.movements.unit.services

import api.m2.movements.shared.membership.RequiresMembership
import api.m2.movements.shared.membership.MembershipCheckAspect
import api.m2.movements.shared.membership.WorkspaceIdResolverRegistry

import api.m2.movements.shared.membership.MembershipDomain
import api.m2.movements.shared.exception.EntityNotFoundException
import api.m2.movements.shared.exception.PermissionDeniedException
import api.m2.movements.dto.identity.UserMe
import api.m2.movements.application.identity.WorkspaceQueryService
import api.m2.movements.application.identity.UserService
import org.aspectj.lang.JoinPoint
import spock.lang.Specification

import java.lang.reflect.Proxy

class MembershipCheckAspectTest extends Specification {

    UserService userService = Mock(UserService)
    WorkspaceQueryService workspaceQueryService = Mock(WorkspaceQueryService)
    WorkspaceIdResolverRegistry resolverRegistry = Mock(WorkspaceIdResolverRegistry)

    MembershipCheckAspect aspect

    def setup() {
        aspect = new MembershipCheckAspect(
                userService,
                workspaceQueryService,
                resolverRegistry
        )
    }

    def userMe(Long id) {
        return UserMe.builder()
                .id(id)
                .email("user@test.com")
                .givenName("User")
                .userType("PERSONAL")
                .metadata(UserMe.Metadata.builder().isFirstLogin(false).hasSeenTour(true).userRole([]).build())
                .build()
    }

    RequiresMembership annotation(MembershipDomain domain, int idParamIndex = 0) {
        return (RequiresMembership) Proxy.newProxyInstance(
                RequiresMembership.classLoader,
                [RequiresMembership] as Class[],
                { proxy, method, args ->
                    switch (method.name) {
                        case "domain": return domain
                        case "idParamIndex": return idParamIndex
                        case "annotationType": return RequiresMembership
                        default: return null
                    }
                } as java.lang.reflect.InvocationHandler
        )
    }

    def buildJoinPoint(Object... args) {
        return Stub(JoinPoint) { getArgs() >> args }
    }

    def "checkMembership - should verify write access for MOVEMENT domain"() {
        given:
        def ann = annotation(MembershipDomain.MOVEMENT)
        def joinPoint = buildJoinPoint(10L)

        resolverRegistry.resolve(MembershipDomain.MOVEMENT, 10L) >> 1L
        userService.getMe() >> userMe(42L)

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        1 * workspaceQueryService.verifyCanWrite(1L)
    }

    def "checkMembership - should use idParamIndex=1 to extract entity id"() {
        given:
        def ann = annotation(MembershipDomain.MOVEMENT, 1)
        def joinPoint = buildJoinPoint(new Object(), 99L)

        resolverRegistry.resolve(MembershipDomain.MOVEMENT, 99L) >> 5L
        userService.getMe() >> userMe(7L)

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        1 * workspaceQueryService.verifyCanWrite(5L)
    }

    def "checkMembership - should throw EntityNotFoundException when MOVEMENT does not exist"() {
        given:
        def ann = annotation(MembershipDomain.MOVEMENT)
        def joinPoint = buildJoinPoint(999L)

        resolverRegistry.resolve(MembershipDomain.MOVEMENT, 999L) >> {
            throw new EntityNotFoundException("Movimiento no encontrado: 999")
        }

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        thrown(EntityNotFoundException)
        0 * workspaceQueryService.verifyCanWrite(_ as Long)
    }

    def "checkMembership - should throw PermissionDeniedException when user is READ_ONLY (MOVEMENT)"() {
        given:
        def ann = annotation(MembershipDomain.MOVEMENT)
        def joinPoint = buildJoinPoint(10L)

        resolverRegistry.resolve(MembershipDomain.MOVEMENT, 10L) >> 1L
        userService.getMe() >> userMe(99L)
        workspaceQueryService.verifyCanWrite(1L) >> {
            throw new PermissionDeniedException("Los miembros de solo lectura no pueden crear ni modificar recursos")
        }

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        thrown(PermissionDeniedException)
    }

    def "checkMembership - should verify write access for INCOME domain"() {
        given:
        def ann = annotation(MembershipDomain.INCOME)
        def joinPoint = buildJoinPoint(20L)

        resolverRegistry.resolve(MembershipDomain.INCOME, 20L) >> 2L
        userService.getMe() >> userMe(42L)

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        1 * workspaceQueryService.verifyCanWrite(2L)
    }

    def "checkMembership - should throw EntityNotFoundException when INCOME does not exist"() {
        given:
        def ann = annotation(MembershipDomain.INCOME)
        def joinPoint = buildJoinPoint(999L)

        resolverRegistry.resolve(MembershipDomain.INCOME, 999L) >> {
            throw new EntityNotFoundException("Ingreso no encontrado: 999")
        }

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        thrown(EntityNotFoundException)
        0 * workspaceQueryService.verifyCanWrite(_ as Long)
    }

    def "checkMembership - should verify write access for SUBSCRIPTION domain"() {
        given:
        def ann = annotation(MembershipDomain.SUBSCRIPTION)
        def joinPoint = buildJoinPoint(30L)

        resolverRegistry.resolve(MembershipDomain.SUBSCRIPTION, 30L) >> 3L
        userService.getMe() >> userMe(42L)

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        1 * workspaceQueryService.verifyCanWrite(3L)
    }

    def "checkMembership - should throw EntityNotFoundException when SUBSCRIPTION does not exist"() {
        given:
        def ann = annotation(MembershipDomain.SUBSCRIPTION)
        def joinPoint = buildJoinPoint(999L)

        resolverRegistry.resolve(MembershipDomain.SUBSCRIPTION, 999L) >> {
            throw new EntityNotFoundException("Servicio no encontrado: 999")
        }

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        thrown(EntityNotFoundException)
        0 * workspaceQueryService.verifyCanWrite(_ as Long)
    }

    def "checkMembership - should throw PermissionDeniedException when user is READ_ONLY (SUBSCRIPTION)"() {
        given:
        def ann = annotation(MembershipDomain.SUBSCRIPTION)
        def joinPoint = buildJoinPoint(30L)

        resolverRegistry.resolve(MembershipDomain.SUBSCRIPTION, 30L) >> 3L
        userService.getMe() >> userMe(99L)
        workspaceQueryService.verifyCanWrite(3L) >> {
            throw new PermissionDeniedException("Los miembros de solo lectura no pueden crear ni modificar recursos")
        }

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        thrown(PermissionDeniedException)
    }

    def "checkMembership - should verify write access for BUDGET domain"() {
        given:
        def ann = annotation(MembershipDomain.BUDGET)
        def joinPoint = buildJoinPoint(40L)

        resolverRegistry.resolve(MembershipDomain.BUDGET, 40L) >> 4L
        userService.getMe() >> userMe(42L)

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        1 * workspaceQueryService.verifyCanWrite(4L)
    }

    def "checkMembership - should throw EntityNotFoundException when BUDGET does not exist"() {
        given:
        def ann = annotation(MembershipDomain.BUDGET)
        def joinPoint = buildJoinPoint(999L)

        resolverRegistry.resolve(MembershipDomain.BUDGET, 999L) >> {
            throw new EntityNotFoundException("Presupuesto no encontrado: 999")
        }

        when:
        aspect.checkMembership(joinPoint, ann)

        then:
        thrown(EntityNotFoundException)
        0 * workspaceQueryService.verifyCanWrite(_ as Long)
    }
}
