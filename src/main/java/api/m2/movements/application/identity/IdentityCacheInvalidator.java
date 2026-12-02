package api.m2.movements.application.identity;

import api.m2.movements.shared.config.CacheConfiguration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
@RequiredArgsConstructor
@Slf4j
public class IdentityCacheInvalidator {

    private static final List<String> AUTHORIZATION_CACHES = List.of(
            CacheConfiguration.IDENTITY_CACHE, CacheConfiguration.WORKSPACE_ROLE_CACHE);

    private final CacheManager cacheManager;

    public void invalidateAuthorization() {
        AUTHORIZATION_CACHES.stream()
                .map(cacheManager::getCache)
                .filter(Objects::nonNull)
                .forEach(Cache::invalidate);
        log.info("Cachés de autorización invalidadas: {}", AUTHORIZATION_CACHES);
    }
}
