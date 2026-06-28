package com.assignment.flashsale.service;

import com.assignment.flashsale.event.PaymentRequestedEvent;
import com.assignment.flashsale.event.PaymentResultEvent;

public interface PaymentEventPublisher {

    void publishPaymentRequested(PaymentRequestedEvent event);

    void publishPaymentSuccess(PaymentResultEvent event);

    void publishPaymentFailed(PaymentResultEvent event);
}
