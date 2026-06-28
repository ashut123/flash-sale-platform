package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import com.assignment.flashsale.domain.OrderStatus;
import com.assignment.flashsale.domain.Payment;
import com.assignment.flashsale.domain.Product;
import com.assignment.flashsale.domain.ProcessedEvent;
import com.assignment.flashsale.domain.SaleOrder;
import com.assignment.flashsale.event.PaymentResultEvent;
import com.assignment.flashsale.exception.ResourceNotFoundException;
import com.assignment.flashsale.repository.OrderRepository;
import com.assignment.flashsale.repository.PaymentRepository;
import com.assignment.flashsale.repository.ProcessedEventRepository;
import com.assignment.flashsale.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentResultService {

    private static final String PROCESSOR_NAME = "PAYMENT_RESULT_APPLIER";

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final ProcessedEventRepository processedEventRepository;

    public PaymentResultService(
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            ProductRepository productRepository,
            ProcessedEventRepository processedEventRepository
    ) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.productRepository = productRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public void apply(PaymentResultEvent event) {
        if (processedEventRepository.existsByProcessorAndEventId(PROCESSOR_NAME, event.eventId())) {
            return;
        }

        SaleOrder order = orderRepository.findByOrderNumberForUpdate(event.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + event.orderId()));
        Payment payment = paymentRepository.findByPaymentNumberForUpdate(event.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + event.paymentId()));
        Product product = productRepository.findByIdForUpdate(order.getProduct().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + order.getProduct().getId()));

        if (event.status() == ForcedPaymentStatus.SUCCESS) {
            applySuccess(order, payment, product);
        } else {
            applyFailure(order, payment, product);
        }

        processedEventRepository.save(new ProcessedEvent(PROCESSOR_NAME, event.eventId()));
    }

    private void applySuccess(SaleOrder order, Payment payment, Product product) {
        if (order.isTerminal()) {
            if (order.getStatus() == OrderStatus.EXPIRED || order.getStatus() == OrderStatus.PAYMENT_FAILED) {
                payment.markRefunded();
                order.markRefunded();
            }
            return;
        }
        product.confirmReservation(order.getQuantity());
        payment.markSuccess(payment.getGatewayTransactionId());
        order.markConfirmed();
    }

    private void applyFailure(SaleOrder order, Payment payment, Product product) {
        payment.markFailed();
        if (order.isAwaitingPayment()) {
            product.releaseReservation(order.getQuantity());
            order.markPaymentFailed();
        }
    }
}
