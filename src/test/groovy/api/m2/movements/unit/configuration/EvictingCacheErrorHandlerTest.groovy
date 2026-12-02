package api.m2.movements.unit.configuration

import api.m2.movements.shared.config.EvictingCacheErrorHandler
import org.springframework.cache.Cache
import spock.lang.Specification

class EvictingCacheErrorHandlerTest extends Specification {

    EvictingCacheErrorHandler handler = new EvictingCacheErrorHandler()
    Cache cache = Mock(Cache)

    def "handleCacheGetError - should evict the unreadable entry instead of failing"() {
        given:
        cache.getName() >> "identity"

        when:
        handler.handleCacheGetError(new RuntimeException("Cannot locate class"), cache, "user@mail.com")

        then:
        1 * cache.evict("user@mail.com")
        noExceptionThrown()
    }

    def "handleCachePutError - should keep the default behavior and rethrow"() {
        when:
        handler.handleCachePutError(new IllegalStateException("redis down"), cache, "k", "v")

        then:
        thrown(IllegalStateException)
    }
}
