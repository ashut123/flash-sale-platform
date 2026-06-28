package com.assignment.flashsale.domain;

import com.assignment.flashsale.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "sale_orders",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_order_user_product", columnNames = {"user_id", "product_id"})
        }
)
public class SaleOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String orderNumber;

    @Column(nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(nullable = false, length = 128)
    private String idempotencyKey;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    protected SaleOrder() {
    }

    public SaleOrder(
            String orderNumber,
            Long userId,
            Product product,
            int quantity,
            BigDecimal amount,
            String idempotencyKey,
            Instant expiresAt
    ) {
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.product = product;
        this.quantity = quantity;
        this.amount = amount;
        this.status = OrderStatus.PENDING;
        this.idempotencyKey = idempotencyKey;
        this.expiresAt = expiresAt;
    }

    public void markPaymentPending() {
        requireStatus(OrderStatus.PENDING, "Only pending orders can be paid");
        status = OrderStatus.PAYMENT_PENDING;
    }

    public void markConfirmed() {
        if (status == OrderStatus.CONFIRMED) {
            return;
        }
        if (status != OrderStatus.PAYMENT_PENDING && status != OrderStatus.PAYMENT_SUCCESS) {
            throw new BusinessRuleException("Order cannot be confirmed from status " + status);
        }
        status = OrderStatus.CONFIRMED;
    }

    public void markPaymentFailed() {
        if (status == OrderStatus.PAYMENT_FAILED) {
            return;
        }
        if (status == OrderStatus.CONFIRMED || status == OrderStatus.EXPIRED || status == OrderStatus.REFUNDED) {
            return;
        }
        status = OrderStatus.PAYMENT_FAILED;
    }

    public void markExpired() {
        if (status == OrderStatus.EXPIRED) {
            return;
        }
        if (status == OrderStatus.CONFIRMED || status == OrderStatus.PAYMENT_SUCCESS) {
            throw new BusinessRuleException("Confirmed orders cannot expire");
        }
        status = OrderStatus.EXPIRED;
    }

    public void markRefunded() {
        status = OrderStatus.REFUNDED;
    }

    public boolean isAwaitingPayment() {
        return status == OrderStatus.PENDING || status == OrderStatus.PAYMENT_PENDING;
    }

    public boolean isTerminal() {
        return status == OrderStatus.CONFIRMED
                || status == OrderStatus.PAYMENT_FAILED
                || status == OrderStatus.FAILED
                || status == OrderStatus.EXPIRED
                || status == OrderStatus.REFUNDED;
    }

    private void requireStatus(OrderStatus required, String message) {
        if (status != required) {
            throw new BusinessRuleException(message + ". Current status: " + status);
        }
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public Long getUserId() {
        return userId;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
