package com.assignment.flashsale.repository;

import com.assignment.flashsale.domain.IdempotencyRecord;
import com.assignment.flashsale.domain.IdempotencyScope;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from IdempotencyRecord r where r.scope = :scope and r.idempotencyKey = :key")
    Optional<IdempotencyRecord> findByScopeAndKeyForUpdate(
            @Param("scope") IdempotencyScope scope,
            @Param("key") String key
    );
}
