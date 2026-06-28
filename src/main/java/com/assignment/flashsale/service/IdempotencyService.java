package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.IdempotencyRecord;
import com.assignment.flashsale.domain.IdempotencyScope;
import com.assignment.flashsale.exception.IdempotencyConflictException;
import com.assignment.flashsale.exception.RequestValidationException;
import com.assignment.flashsale.repository.IdempotencyRecordRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;
    private final Optional<RedisIdempotencyCache> redisCache;

    public IdempotencyService(
            IdempotencyRecordRepository repository,
            ObjectMapper objectMapper,
            Optional<RedisIdempotencyCache> redisCache
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper.copy()
                .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
        this.redisCache = redisCache;
    }

    public String hashPayload(Object payload) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(payload);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(json));
        } catch (JsonProcessingException exception) {
            throw new RequestValidationException("Unable to serialize request payload");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 digest is not available", exception);
        }
    }

    public Optional<CachedIdempotency> findCachedCompleted(
            IdempotencyScope scope,
            String key,
            String payloadHash
    ) {
        validateKey(key);
        Optional<CachedIdempotency> cached = redisCache.flatMap(cache -> cache.get(scope, key));
        cached.ifPresent(value -> validatePayloadHash(value.payloadHash(), payloadHash));
        return cached.filter(CachedIdempotency::completed);
    }

    @Transactional
    public IdempotencyRecord begin(IdempotencyScope scope, String key, String payloadHash) {
        validateKey(key);
        Optional<IdempotencyRecord> existing = repository.findByScopeAndKeyForUpdate(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            validatePayloadHash(record.getPayloadHash(), payloadHash);
            if (!record.isCompleted()) {
                throw new IdempotencyConflictException("Request with this idempotency key is still being processed");
            }
            return record;
        }
        return repository.saveAndFlush(new IdempotencyRecord(scope, key, payloadHash));
    }

    @Transactional
    public void complete(IdempotencyRecord record, String resourceType, String resourceId) {
        record.complete(resourceType, resourceId);
        redisCache.ifPresent(cache -> cache.put(
                record.getScope(),
                record.getIdempotencyKey(),
                record.getPayloadHash(),
                resourceType,
                resourceId
        ));
    }

    private void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new RequestValidationException("Idempotency-Key header is required");
        }
        if (key.getBytes(StandardCharsets.UTF_8).length > 128) {
            throw new RequestValidationException("Idempotency-Key must be 128 bytes or less");
        }
    }

    private void validatePayloadHash(String existingHash, String incomingHash) {
        if (!existingHash.equals(incomingHash)) {
            throw new IdempotencyConflictException("Same idempotency key received with different payload");
        }
    }

    public record CachedIdempotency(
            String payloadHash,
            String resourceType,
            String resourceId
    ) {
        boolean completed() {
            return resourceId != null && !resourceId.isBlank();
        }
    }
}
