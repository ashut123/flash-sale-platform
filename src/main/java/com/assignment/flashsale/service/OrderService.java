package com.assignment.flashsale.service;

import com.assignment.flashsale.domain.IdempotencyRecord;
import com.assignment.flashsale.domain.IdempotencyScope;
import com.assignment.flashsale.domain.Product;
import com.assignment.flashsale.domain.SaleOrder;
import com.assignment.flashsale.dto.CreateOrderRequest;
import com.assignment.flashsale.dto.OrderResponse;
import com.assignment.flashsale.exception.BusinessRuleException;
import com.assignment.flashsale.exception.ResourceNotFoundException;
import com.assignment.flashsale.repository.OrderRepository;
import com.assignment.flashsale.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final IdempotencyService idempotencyService;
    private final NumberGenerator numberGenerator;
    private final Duration reservationTtl;
    private final Clock clock;

    public OrderService(
            ProductRepository productRepository,
            OrderRepository orderRepository,
            IdempotencyService idempotencyService,
            NumberGenerator numberGenerator,
            @Value("${app.order.reservation-ttl}") Duration reservationTtl,
            Clock clock
    ) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.idempotencyService = idempotencyService;
        this.numberGenerator = numberGenerator;
        this.reservationTtl = reservationTtl;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request, String idempotencyKey) {
        String payloadHash = idempotencyService.hashPayload(request);
        var cached = idempotencyService.findCachedCompleted(
                IdempotencyScope.ORDER_CREATE,
                idempotencyKey,
                payloadHash
        );
        if (cached.isPresent()) {
            return get(cached.get().resourceId());
        }

        IdempotencyRecord idempotency = idempotencyService.begin(
                IdempotencyScope.ORDER_CREATE,
                idempotencyKey,
                payloadHash
        );
        if (idempotency.isCompleted()) {
            return get(idempotency.getResourceId());
        }

        Product product = productRepository.findByIdForUpdate(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + request.productId()));
        LocalDateTime now = LocalDateTime.now(clock);
        if (!product.isSaleActive(now)) {
            throw new BusinessRuleException("Orders can only be placed during the active sale window");
        }
        if (orderRepository.existsByUserIdAndProductId(request.userId(), product.getId())) {
            throw new BusinessRuleException("Same user can purchase a product only once");
        }

        product.reserve(request.quantity());
        BigDecimal amount = product.getPrice().multiply(BigDecimal.valueOf(request.quantity()));
        SaleOrder order = new SaleOrder(
                numberGenerator.orderNumber(),
                request.userId(),
                product,
                request.quantity(),
                amount,
                idempotencyKey,
                Instant.now(clock).plus(reservationTtl)
        );
        SaleOrder savedOrder = orderRepository.save(order);
        idempotencyService.complete(idempotency, "ORDER", savedOrder.getOrderNumber());
        return toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(String orderNumber) {
        return orderRepository.findByOrderNumberWithProduct(orderNumber)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
    }

    OrderResponse toResponse(SaleOrder order) {
        return new OrderResponse(
                order.getOrderNumber(),
                order.getUserId(),
                order.getProduct().getId(),
                order.getQuantity(),
                order.getAmount(),
                order.getStatus(),
                order.getExpiresAt(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
