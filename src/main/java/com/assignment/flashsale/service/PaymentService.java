package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.IdempotencyRecord;
import com.assignment.flashsale.domain.IdempotencyScope;
import com.assignment.flashsale.domain.Payment;
import com.assignment.flashsale.domain.Product;
import com.assignment.flashsale.domain.SaleOrder;
import com.assignment.flashsale.dto.InitiatePaymentRequest;
import com.assignment.flashsale.dto.PaymentResponse;
import com.assignment.flashsale.event.PaymentRequestedEvent;
import com.assignment.flashsale.exception.BusinessRuleException;
import com.assignment.flashsale.exception.ResourceNotFoundException;
import com.assignment.flashsale.repository.OrderRepository;
import com.assignment.flashsale.repository.PaymentRepository;
import com.assignment.flashsale.repository.ProductRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class PaymentService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final PaymentRepository paymentRepository;
    private final IdempotencyService idempotencyService;
    private final NumberGenerator numberGenerator;
    private final PaymentEventPublisher eventPublisher;
    private final Clock clock;

    public PaymentService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            PaymentRepository paymentRepository,
            IdempotencyService idempotencyService,
            NumberGenerator numberGenerator,
            PaymentEventPublisher eventPublisher,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.paymentRepository = paymentRepository;
        this.idempotencyService = idempotencyService;
        this.numberGenerator = numberGenerator;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public PaymentResponse initiate(InitiatePaymentRequest request, String idempotencyKey) {
        String payloadHash = idempotencyService.hashPayload(request);
        var cached = idempotencyService.findCachedCompleted(
                IdempotencyScope.PAYMENT_INITIATE,
                idempotencyKey,
                payloadHash
        );
        if (cached.isPresent()) {
            return get(cached.get().resourceId());
        }

        IdempotencyRecord idempotency = idempotencyService.begin(
                IdempotencyScope.PAYMENT_INITIATE,
                idempotencyKey,
                payloadHash
        );
        if (idempotency.isCompleted()) {
            return get(idempotency.getResourceId());
        }

        SaleOrder order = orderRepository.findByOrderNumberForUpdate(request.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + request.orderId()));
        if (order.getAmount().compareTo(request.amount()) != 0) {
            throw new BusinessRuleException("Payment amount must match order amount");
        }
        Instant now = Instant.now(clock);
        if (!order.getExpiresAt().isAfter(now)) {
            expireBeforePayment(order);
            throw new BusinessRuleException("Order reservation has expired");
        }
        order.markPaymentPending();

        Payment payment = new Payment(
                numberGenerator.paymentNumber(),
                order,
                request.amount(),
                request.paymentMethod(),
                idempotencyKey,
                request.forceStatus()
        );
        Payment savedPayment = paymentRepository.save(payment);
        idempotencyService.complete(idempotency, "PAYMENT", savedPayment.getPaymentNumber());

        PaymentRequestedEvent event = new PaymentRequestedEvent(
                numberGenerator.eventId("EVT-PAYMENT-REQUESTED"),
                savedPayment.getPaymentNumber(),
                order.getOrderNumber(),
                savedPayment.getAmount(),
                savedPayment.getPaymentMethod(),
                savedPayment.getForceStatus(),
                Instant.now(clock)
        );
        afterCommit(() -> eventPublisher.publishPaymentRequested(event));
        return toResponse(savedPayment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(String paymentNumber) {
        return paymentRepository.findByPaymentNumber(paymentNumber)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentNumber));
    }

    PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getPaymentNumber(),
                payment.getOrder().getOrderNumber(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getStatus(),
                payment.getForceStatus(),
                payment.getGatewayTransactionId(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }

    private void expireBeforePayment(SaleOrder order) {
        Product product = productRepository.findByIdForUpdate(order.getProduct().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + order.getProduct().getId()));
        if (order.isAwaitingPayment()) {
            product.releaseReservation(order.getQuantity());
            order.markExpired();
        }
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
