package com.assignment.flashsale.event;

import com.assignment.flashsale.service.PaymentProcessorService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentRequestedKafkaConsumer {

    private final PaymentProcessorService paymentProcessorService;

    public PaymentRequestedKafkaConsumer(PaymentProcessorService paymentProcessorService) {
        this.paymentProcessorService = paymentProcessorService;
    }

    @KafkaListener(topics = "${app.topics.payment-requested}")
    public void consume(PaymentRequestedEvent event) {
        paymentProcessorService.process(event);
    }
}
