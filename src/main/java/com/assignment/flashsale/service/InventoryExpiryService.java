package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.OrderStatus;
import com.assignment.flashsale.domain.Payment;
import com.assignment.flashsale.domain.PaymentStatus;
import com.assignment.flashsale.domain.Product;
import com.assignment.flashsale.domain.SaleOrder;
import com.assignment.flashsale.exception.ResourceNotFoundException;
import com.assignment.flashsale.repository.OrderRepository;
import com.assignment.flashsale.repository.PaymentRepository;
import com.assignment.flashsale.repository.ProductRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryExpiryService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;

    public InventoryExpiryService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            PaymentRepository paymentRepository,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.paymentRepository = paymentRepository;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.order.expiry-scan-rate:PT15S}")
    @Transactional
    public void expireOverdueReservations() {
        List<SaleOrder> candidates = orderRepository.findExpiredCandidatesForUpdate(
                List.of(OrderStatus.PENDING, OrderStatus.PAYMENT_PENDING),
                Instant.now(clock)
        );
        for (SaleOrder order : candidates) {
            expire(order);
        }
    }

    private void expire(SaleOrder order) {
        if (!order.isAwaitingPayment()) {
            return;
        }
        Product product = productRepository.findByIdForUpdate(order.getProduct().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + order.getProduct().getId()));
        product.releaseReservation(order.getQuantity());
        order.markExpired();

        paymentRepository.findByOrderOrderNumber(order.getOrderNumber())
                .filter(payment -> payment.getStatus() == PaymentStatus.PENDING)
                .ifPresent(Payment::markExpired);
    }
}
