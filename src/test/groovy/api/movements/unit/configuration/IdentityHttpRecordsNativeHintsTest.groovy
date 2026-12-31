package api.movements.unit.configuration

import api.movements.dto.identity.SetDefaultWorkspaceRequest
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import spock.lang.Specification

class IdentityHttpRecordsNativeHintsTest extends Specification {

    def "SetDefaultWorkspaceRequest - should be registered for reflection binding in the native image"() {
        expect:
        SetDefaultWorkspaceRequest.isAnnotationPresent(RegisterReflectionForBinding)
    }
}
