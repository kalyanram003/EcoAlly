package com.backend.ecoally.config;

import com.backend.ecoally.service.LeaderboardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;

/**
 * Redis cache settings, active when spring.cache.type=redis.
 * Values are stored as JSON with a fixed target type (not Java serialisation),
 * each entry expires after a TTL, and evictions wait for the surrounding
 * transaction to commit so a reader cannot re-cache data that is about to change.
 */
@Configuration
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
public class RedisCacheConfig {

    @Bean
    public RedisCacheManagerBuilderCustomizer ecoAllyCaches(ObjectMapper objectMapper,
            @Value("${app.cache.leaderboard-ttl-seconds:60}") long leaderboardTtl) {
        var leaderboardJson = new Jackson2JsonRedisSerializer<>(objectMapper, LeaderboardService.Board.class);
        return builder -> builder
                .transactionAware()
                .withCacheConfiguration(LeaderboardService.CACHE, RedisCacheConfiguration.defaultCacheConfig()
                        .entryTtl(Duration.ofSeconds(leaderboardTtl))
                        .disableCachingNullValues()
                        .serializeValuesWith(SerializationPair.fromSerializer(leaderboardJson)));
    }
}
