package com.aegis.platform.common.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class DistributedStateCache {

    private static final Logger log = LoggerFactory.getLogger(DistributedStateCache.class);

    private final ObjectMapper objectMapper;
    private final RedisTemplate<String, String> redisTemplate;
    private final AegisRedisProperties properties;
    private final Map<String, String> localFallback = new ConcurrentHashMap<>();

    public DistributedStateCache(
            ObjectMapper objectMapper,
            RedisTemplate<String, String> redisTemplate,
            AegisRedisProperties properties
    ) {
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    public <T> Optional<T> get(String namespace, String key, Class<T> type) {
        String cacheKey = key(namespace, key);
        String payload = read(cacheKey);
        if (payload == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(payload, type));
        } catch (JsonProcessingException ex) {
            log.warn("Unable to deserialize cached payload for {}", cacheKey, ex);
            localFallback.remove(cacheKey);
            return Optional.empty();
        }
    }

    public void put(String namespace, String key, Object value) {
        put(namespace, key, value, properties.getDefaultTtl());
    }

    public void put(String namespace, String key, Object value, Duration ttl) {
        String cacheKey = key(namespace, key);
        try {
            String payload = objectMapper.writeValueAsString(value);
            localFallback.put(cacheKey, payload);
            if (properties.isEnabled() && redisTemplate != null) {
                redisTemplate.opsForValue().set(cacheKey, payload, ttl);
            }
        } catch (Exception ex) {
            log.warn("Unable to cache state for {}", cacheKey, ex);
        }
    }

    public void evict(String namespace, String key) {
        String cacheKey = key(namespace, key);
        localFallback.remove(cacheKey);
        try {
            if (properties.isEnabled() && redisTemplate != null) {
                redisTemplate.delete(cacheKey);
            }
        } catch (Exception ex) {
            log.warn("Unable to evict cache key {}", cacheKey, ex);
        }
    }

    private String read(String cacheKey) {
        if (properties.isEnabled() && redisTemplate != null) {
            try {
                String fromRedis = redisTemplate.opsForValue().get(cacheKey);
                if (fromRedis != null) {
                    localFallback.put(cacheKey, fromRedis);
                    return fromRedis;
                }
            } catch (Exception ex) {
                log.warn("Unable to read cache key {} from Redis; falling back to local state", cacheKey, ex);
            }
        }
        return localFallback.get(cacheKey);
    }

    private String key(String namespace, String key) {
        return properties.getKeyPrefix() + ":" + namespace + ":" + key;
    }
}
