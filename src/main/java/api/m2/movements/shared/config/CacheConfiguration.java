package api.m2.movements.shared.config;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.time.Duration;

@Configuration
@RequiredArgsConstructor
public class CacheConfiguration implements CachingConfigurer {

    public static final String CURRENCY_CACHE = "currency";
    public static final String NAMES_CACHE = "names";
    public static final String IDENTITY_CACHE = "identity";
    public static final String WORKSPACE_ROLE_CACHE = "workspace-role";

    private static final String KEY_PREFIX = "api-movements:";
    private static final Duration CURRENCY_TTL = Duration.ofHours(5);
    private static final Duration IDENTITY_TTL = Duration.ofHours(5);
    private static final Duration WORKSPACE_ROLE_TTL = Duration.ofMinutes(2);
    private static final Duration NAMES_TTL = Duration.ofMinutes(10);

    private final EvictingCacheErrorHandler errorHandler;

    @Override
    public CacheErrorHandler errorHandler() {
        return this.errorHandler;
    }

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration defaultConfig = baseCacheConfig().disableCachingNullValues();
        RedisCacheConfiguration identityConfig = baseCacheConfig();

        RedisCacheWriter cacheWriter = RedisCacheWriter.create(connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);

        return RedisCacheManager.builder(cacheWriter)
                .cacheDefaults(defaultConfig)
                .withCacheConfiguration(CURRENCY_CACHE, defaultConfig.entryTtl(CURRENCY_TTL))
                .withCacheConfiguration(IDENTITY_CACHE, identityConfig.entryTtl(IDENTITY_TTL))
                .withCacheConfiguration(WORKSPACE_ROLE_CACHE, defaultConfig.entryTtl(WORKSPACE_ROLE_TTL))
                .withCacheConfiguration(NAMES_CACHE, defaultConfig.entryTtl(NAMES_TTL))
                .build();
    }

    private static RedisCacheConfiguration baseCacheConfig() {
        var typeValidator = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType(Object.class)
                .build();

        var serializer = GenericJacksonJsonRedisSerializer.create(
                builder -> builder.enableDefaultTyping(typeValidator)
                        .customize(mapperBuilder -> mapperBuilder.disable(
                                DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)));

        return RedisCacheConfiguration.defaultCacheConfig()
                .computePrefixWith(cacheName -> KEY_PREFIX + cacheName + "::")
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));
    }
}
