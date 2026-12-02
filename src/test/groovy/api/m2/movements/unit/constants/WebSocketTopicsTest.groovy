package api.m2.movements.unit.constants

import api.m2.movements.shared.websocket.WebSocketTopics
import spock.lang.Specification
import spock.lang.Unroll

class WebSocketTopicsTest extends Specification {

    private static List<java.util.regex.Pattern> all() {
        WebSocketTopics.WORKSPACE_SCOPED + WebSocketTopics.EMAIL_SCOPED + [WebSocketTopics.SUBJECT_SCOPED]
    }

    @Unroll
    def "builder output #topic should be accepted by exactly one subscription pattern"() {
        expect:
        all().count { it.matcher(topic).matches() } == 1

        where:
        topic << [
                WebSocketTopics.movementsNew(7L),
                WebSocketTopics.movementsDelete(7L),
                WebSocketTopics.servicesNew(7L),
                WebSocketTopics.servicesUpdate(7L),
                WebSocketTopics.servicesRemove(7L),
                WebSocketTopics.categoriesUpdate(7L),
                WebSocketTopics.notificationsNew(7L),
                WebSocketTopics.workspaceMembersUpdate(7L),
                WebSocketTopics.invitationsNew("a@b.com"),
                WebSocketTopics.membershipRemoved("a@b.com"),
                WebSocketTopics.workspacesDefault("11111111-2222-3333-4444-555555555555")
        ]
    }

    def "workspace-scoped patterns capture the workspace id as the first group"() {
        when:
        def matcher = WebSocketTopics.WORKSPACE_SCOPED[0].matcher(WebSocketTopics.movementsNew(42L))

        then:
        matcher.matches()
        matcher.group(1) == "42"
    }

    @Unroll
    def "unknown destination #topic should match no pattern"() {
        expect:
        all().every { !it.matcher(topic).matches() }

        where:
        topic << ["/topic/movimientos/7/other", "/topic/movimientos/abc/new", "/topic/unknown/7/new", "/queue/x"]
    }
}
