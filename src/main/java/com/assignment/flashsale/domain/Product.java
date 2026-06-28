package com.assignment.flashsale.domain;

import com.assignment.flashsale.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private long availableStock;

    @Column(nullable = false)
    private long reservedStock;

    @Column(nullable = false)
    private LocalDateTime saleStartTime;

    @Column(nullable = false)
    private LocalDateTime saleEndTime;

    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Product() {
    }

    public Product(String name, BigDecimal price, long stock, LocalDateTime saleStartTime, LocalDateTime saleEndTime) {
        if (!saleEndTime.isAfter(saleStartTime)) {
            throw new BusinessRuleException("Sale end time must be after sale start time");
        }
        this.name = name;
        this.price = price;
        this.availableStock = stock;
        this.reservedStock = 0;
        this.saleStartTime = saleStartTime;
        this.saleEndTime = saleEndTime;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Quantity must be positive");
        }
        if (availableStock < quantity) {
            throw new BusinessRuleException("Insufficient inventory");
        }
        availableStock -= quantity;
        reservedStock += quantity;
    }

    public void confirmReservation(int quantity) {
        if (reservedStock < quantity) {
            throw new BusinessRuleException("Reserved inventory is lower than order quantity");
        }
        reservedStock -= quantity;
    }

    public void releaseReservation(int quantity) {
        if (reservedStock < quantity) {
            throw new BusinessRuleException("Reserved inventory is lower than order quantity");
        }
        reservedStock -= quantity;
        availableStock += quantity;
    }

    public boolean isSaleActive(LocalDateTime now) {
        return !now.isBefore(saleStartTime) && now.isBefore(saleEndTime);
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

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public long getAvailableStock() {
        return availableStock;
    }

    public long getReservedStock() {
        return reservedStock;
    }

    public LocalDateTime getSaleStartTime() {
        return saleStartTime;
    }

    public LocalDateTime getSaleEndTime() {
        return saleEndTime;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
