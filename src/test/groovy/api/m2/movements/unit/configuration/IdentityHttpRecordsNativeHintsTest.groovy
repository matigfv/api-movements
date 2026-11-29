package api.m2.movements.unit.configuration

import api.m2.movements.records.identity.SetDefaultWorkspaceRequest
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import spock.lang.Specification

/**
 * Records used only as an HTTP body towards api-identity are never touched by Spring MVC binding, so
 * the native image would not know to keep their reflection metadata. A missing registration fails
 * only in prod (closed-world reflection), never on the JVM tests — so we pin it here.
 */
class IdentityHttpRecordsNativeHintsTest extends Specification {

    def "SetDefaultWorkspaceRequest - should be registered for reflection binding in the native image"() {
        expect:
        SetDefaultWorkspaceRequest.isAnnotationPresent(RegisterReflectionForBinding)
    }
}
