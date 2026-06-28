package com.assignment.flashsale.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "processed_events",
        uniqueConstraints = @UniqueConstraint(name = "uq_processed_processor_event", columnNames = {"processor", "event_id"})
)
public class ProcessedEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String processor;

    @Column(nullable = false, length = 128)
    private String eventId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ProcessedEvent() {
    }

    public ProcessedEvent(String processor, String eventId) {
        this.processor = processor;
        this.eventId = eventId;
    }

    @PrePersist
    void prePersist() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getProcessor() {
        return processor;
    }

    public String getEventId() {
        return eventId;
    }
}
