package com.assignment.flashsale.service;

import com.assignment.flashsale.event.PaymentRequestedEvent;
import com.assignment.flashsale.event.PaymentResultEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false")
public class InMemoryPaymentEventPublisher implements PaymentEventPublisher {

    private final List<PaymentRequestedEvent> requestedEvents = new CopyOnWriteArrayList<>();
    private final List<PaymentResultEvent> successEvents = new CopyOnWriteArrayList<>();
    private final List<PaymentResultEvent> failedEvents = new CopyOnWriteArrayList<>();

    @Override
    public void publishPaymentRequested(PaymentRequestedEvent event) {
        requestedEvents.add(event);
    }

    @Override
    public void publishPaymentSuccess(PaymentResultEvent event) {
        successEvents.add(event);
    }

    @Override
    public void publishPaymentFailed(PaymentResultEvent event) {
        failedEvents.add(event);
    }

    public List<PaymentRequestedEvent> requestedEvents() {
        return List.copyOf(requestedEvents);
    }

    public List<PaymentResultEvent> successEvents() {
        return List.copyOf(successEvents);
    }

    public List<PaymentResultEvent> failedEvents() {
        return List.copyOf(failedEvents);
    }

    public void clear() {
        requestedEvents.clear();
        successEvents.clear();
        failedEvents.clear();
    }
}
