package com.assignment.flashsale.domain;

public enum OrderStatus {
    PENDING,
    PAYMENT_PENDING,
    PAYMENT_SUCCESS,
    PAYMENT_FAILED,
    CONFIRMED,
    FAILED,
    EXPIRED,
    REFUNDED
}
