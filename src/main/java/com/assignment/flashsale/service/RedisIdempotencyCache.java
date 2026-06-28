package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.IdempotencyScope;
import java.time.Duration;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true", matchIfMissing = true)
public class RedisIdempotencyCache {

    private static final Duration TTL = Duration.ofHours(12);

    private final StringRedisTemplate redisTemplate;

    public RedisIdempotencyCache(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public Optional<IdempotencyService.CachedIdempotency> get(IdempotencyScope scope, String key) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey(scope, key));
            if (value == null) {
                return Optional.empty();
            }
            String[] parts = value.split("\\|", 3);
            if (parts.length != 3) {
                return Optional.empty();
            }
            return Optional.of(new IdempotencyService.CachedIdempotency(parts[0], parts[1], parts[2]));
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }

    public void put(IdempotencyScope scope, String key, String payloadHash, String resourceType, String resourceId) {
        try {
            String value = payloadHash + "|" + resourceType + "|" + resourceId;
            redisTemplate.opsForValue().set(redisKey(scope, key), value, TTL);
        } catch (RuntimeException ignored) {
            // Redis is a cache only. The database idempotency row remains authoritative.
        }
    }

    private String redisKey(IdempotencyScope scope, String key) {
        return "idempotency:" + scope.name() + ":" + key;
    }
}
