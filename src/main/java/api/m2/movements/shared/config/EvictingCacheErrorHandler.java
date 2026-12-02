package api.m2.movements.shared.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.SimpleCacheErrorHandler;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EvictingCacheErrorHandler extends SimpleCacheErrorHandler {

    @Override
    public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
        log.warn("Entrada de cache ilegible en '{}' key={}, se descarta: {}", cache.getName(), key, exception.getMessage());
        cache.evict(key);
    }
}
