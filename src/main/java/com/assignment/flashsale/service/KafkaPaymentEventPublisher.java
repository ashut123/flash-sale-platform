package com.assignment.flashsale.service;

import com.assignment.flashsale.event.PaymentRequestedEvent;
import com.assignment.flashsale.event.PaymentResultEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaPaymentEventPublisher implements PaymentEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String paymentRequestedTopic;
    private final String paymentSuccessTopic;
    private final String paymentFailedTopic;

    public KafkaPaymentEventPublisher(
            KafkaTemplate<String, Object> kafkaTemplate,
            @Value("${app.topics.payment-requested}") String paymentRequestedTopic,
            @Value("${app.topics.payment-success}") String paymentSuccessTopic,
            @Value("${app.topics.payment-failed}") String paymentFailedTopic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.paymentRequestedTopic = paymentRequestedTopic;
        this.paymentSuccessTopic = paymentSuccessTopic;
        this.paymentFailedTopic = paymentFailedTopic;
    }

    @Override
    public void publishPaymentRequested(PaymentRequestedEvent event) {
        kafkaTemplate.send(paymentRequestedTopic, event.orderId(), event);
    }

    @Override
    public void publishPaymentSuccess(PaymentResultEvent event) {
        kafkaTemplate.send(paymentSuccessTopic, event.orderId(), event);
    }

    @Override
    public void publishPaymentFailed(PaymentResultEvent event) {
        kafkaTemplate.send(paymentFailedTopic, event.orderId(), event);
    }
}
