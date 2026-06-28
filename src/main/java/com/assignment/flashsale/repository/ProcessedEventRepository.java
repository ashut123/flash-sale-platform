package com.assignment.flashsale.repository;

import com.assignment.flashsale.domain.ProcessedEvent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, Long> {

    boolean existsByProcessorAndEventId(String processor, String eventId);

    Optional<ProcessedEvent> findByProcessorAndEventId(String processor, String eventId);
}
