package com.assignment.flashsale.event;

import com.assignment.flashsale.service.PaymentResultService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentResultKafkaConsumer {

    private final PaymentResultService paymentResultService;

    public PaymentResultKafkaConsumer(PaymentResultService paymentResultService) {
        this.paymentResultService = paymentResultService;
    }

    @KafkaListener(topics = {"${app.topics.payment-success}", "${app.topics.payment-failed}"})
    public void consume(PaymentResultEvent event) {
        paymentResultService.apply(event);
    }
}
