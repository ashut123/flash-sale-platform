package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import com.assignment.flashsale.domain.Payment;
import com.assignment.flashsale.domain.PaymentStatus;
import com.assignment.flashsale.domain.ProcessedEvent;
import com.assignment.flashsale.event.PaymentRequestedEvent;
import com.assignment.flashsale.event.PaymentResultEvent;
import com.assignment.flashsale.exception.ResourceNotFoundException;
import com.assignment.flashsale.repository.PaymentRepository;
import com.assignment.flashsale.repository.ProcessedEventRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class PaymentProcessorService {

    private static final String PROCESSOR_NAME = "PAYMENT_PROCESSOR";

    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentEventPublisher eventPublisher;
    private final NumberGenerator numberGenerator;
    private final SecureRandom random = new SecureRandom();
    private final double successRate;
    private final Clock clock;

    public PaymentProcessorService(
            PaymentRepository paymentRepository,
            ProcessedEventRepository processedEventRepository,
            PaymentEventPublisher eventPublisher,
            NumberGenerator numberGenerator,
            @Value("${app.payment.success-rate}") double successRate,
            Clock clock
    ) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.eventPublisher = eventPublisher;
        this.numberGenerator = numberGenerator;
        this.successRate = successRate;
        this.clock = clock;
    }

    @Transactional
    public void process(PaymentRequestedEvent event) {
        if (processedEventRepository.existsByProcessorAndEventId(PROCESSOR_NAME, event.eventId())) {
            return;
        }

        Payment payment = paymentRepository.findByPaymentNumberForUpdate(event.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + event.paymentId()));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            processedEventRepository.save(new ProcessedEvent(PROCESSOR_NAME, event.eventId()));
            return;
        }

        ForcedPaymentStatus outcome = resolveOutcome(event);
        PaymentResultEvent resultEvent = new PaymentResultEvent(
                numberGenerator.eventId(outcome == ForcedPaymentStatus.SUCCESS ? "EVT-PAYMENT-SUCCESS" : "EVT-PAYMENT-FAILED"),
                event.eventId(),
                event.paymentId(),
                event.orderId(),
                outcome,
                event.amount(),
                Instant.now(clock)
        );

        if (outcome == ForcedPaymentStatus.SUCCESS) {
            payment.markSuccess("GTW-" + numberGenerator.eventId("TXN"));
            afterCommit(() -> eventPublisher.publishPaymentSuccess(resultEvent));
        } else {
            payment.markFailed();
            afterCommit(() -> eventPublisher.publishPaymentFailed(resultEvent));
        }
        processedEventRepository.save(new ProcessedEvent(PROCESSOR_NAME, event.eventId()));
    }

    private ForcedPaymentStatus resolveOutcome(PaymentRequestedEvent event) {
        if (event.forceStatus() != null) {
            return event.forceStatus();
        }
        return random.nextDouble() < successRate ? ForcedPaymentStatus.SUCCESS : ForcedPaymentStatus.FAILED;
    }

    private void afterCommit(Runnable runnable) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            runnable.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                runnable.run();
            }
        });
    }
}
