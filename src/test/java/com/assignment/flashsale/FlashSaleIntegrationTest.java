package com.assignment.flashsale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.assignment.flashsale.domain.ForcedPaymentStatus;
import com.assignment.flashsale.domain.OrderStatus;
import com.assignment.flashsale.domain.PaymentMethod;
import com.assignment.flashsale.domain.PaymentStatus;
import com.assignment.flashsale.dto.CreateOrderRequest;
import com.assignment.flashsale.dto.CreateProductRequest;
import com.assignment.flashsale.dto.InitiatePaymentRequest;
import com.assignment.flashsale.dto.OrderResponse;
import com.assignment.flashsale.dto.PaymentResponse;
import com.assignment.flashsale.dto.ProductResponse;
import com.assignment.flashsale.event.PaymentRequestedEvent;
import com.assignment.flashsale.event.PaymentResultEvent;
import com.assignment.flashsale.exception.IdempotencyConflictException;
import com.assignment.flashsale.repository.IdempotencyRecordRepository;
import com.assignment.flashsale.repository.OrderRepository;
import com.assignment.flashsale.repository.PaymentRepository;
import com.assignment.flashsale.repository.ProcessedEventRepository;
import com.assignment.flashsale.repository.ProductRepository;
import com.assignment.flashsale.service.InMemoryPaymentEventPublisher;
import com.assignment.flashsale.service.OrderService;
import com.assignment.flashsale.service.PaymentProcessorService;
import com.assignment.flashsale.service.PaymentResultService;
import com.assignment.flashsale.service.PaymentService;
import com.assignment.flashsale.service.ProductService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class FlashSaleIntegrationTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentProcessorService paymentProcessorService;

    @Autowired
    private PaymentResultService paymentResultService;

    @Autowired
    private InMemoryPaymentEventPublisher eventPublisher;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @BeforeEach
    void clearEvents() {
        eventPublisher.clear();
    }

    @AfterEach
    void cleanDatabase() {
        processedEventRepository.deleteAll();
        paymentRepository.deleteAll();
        orderRepository.deleteAll();
        idempotencyRecordRepository.deleteAll();
        productRepository.deleteAll();
    }

    @Test
    void successfulOrderFlowConfirmsOrderAndConsumesReservedInventory() {
        ProductResponse product = createActiveProduct(5);

        OrderResponse order = orderService.create(
                new CreateOrderRequest(101L, product.id(), 2),
                "order-success-1"
        );
        assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(productService.get(product.id()).availableStock()).isEqualTo(3);
        assertThat(productService.get(product.id()).reservedStock()).isEqualTo(2);

        PaymentResponse payment = paymentService.initiate(
                new InitiatePaymentRequest(order.orderId(), order.amount(), PaymentMethod.UPI, ForcedPaymentStatus.SUCCESS),
                "payment-success-1"
        );
        assertThat(payment.status()).isEqualTo(PaymentStatus.PENDING);

        PaymentRequestedEvent requestedEvent = last(eventPublisher.requestedEvents());
        paymentProcessorService.process(requestedEvent);
        PaymentResultEvent successEvent = last(eventPublisher.successEvents());
        paymentResultService.apply(successEvent);

        OrderResponse confirmed = orderService.get(order.orderId());
        PaymentResponse completedPayment = paymentService.get(payment.paymentId());
        ProductResponse finalProduct = productService.get(product.id());

        assertThat(confirmed.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(completedPayment.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(finalProduct.availableStock()).isEqualTo(3);
        assertThat(finalProduct.reservedStock()).isZero();
    }

    @Test
    void failedPaymentReleasesReservationAndMarksOrderFailed() {
        ProductResponse product = createActiveProduct(3);
        OrderResponse order = orderService.create(
                new CreateOrderRequest(102L, product.id(), 2),
                "order-fail-1"
        );

        PaymentResponse payment = paymentService.initiate(
                new InitiatePaymentRequest(order.orderId(), order.amount(), PaymentMethod.UPI, ForcedPaymentStatus.FAILED),
                "payment-fail-1"
        );
        paymentProcessorService.process(last(eventPublisher.requestedEvents()));
        paymentResultService.apply(last(eventPublisher.failedEvents()));

        OrderResponse failedOrder = orderService.get(order.orderId());
        PaymentResponse failedPayment = paymentService.get(payment.paymentId());
        ProductResponse finalProduct = productService.get(product.id());

        assertThat(failedOrder.status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(failedPayment.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(finalProduct.availableStock()).isEqualTo(3);
        assertThat(finalProduct.reservedStock()).isZero();
    }

    @Test
    void duplicateOrderRequestReturnsSameOrderAndPayloadMismatchIsRejected() {
        ProductResponse product = createActiveProduct(10);
        CreateOrderRequest request = new CreateOrderRequest(103L, product.id(), 2);

        OrderResponse first = orderService.create(request, "order-duplicate-1");
        OrderResponse second = orderService.create(request, "order-duplicate-1");

        assertThat(second.orderId()).isEqualTo(first.orderId());
        assertThat(productService.get(product.id()).availableStock()).isEqualTo(8);
        assertThat(productService.get(product.id()).reservedStock()).isEqualTo(2);

        assertThatThrownBy(() -> orderService.create(
                new CreateOrderRequest(103L, product.id(), 1),
                "order-duplicate-1"
        )).isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void concurrentOrderPlacementNeverOversellsInventory() throws Exception {
        ProductResponse product = createActiveProduct(10);
        int users = 50;
        ExecutorService executor = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Boolean>> calls = new ArrayList<>();

        for (int i = 0; i < users; i++) {
            long userId = 1_000L + i;
            String key = "concurrent-order-" + i;
            calls.add(() -> {
                start.await();
                try {
                    orderService.create(new CreateOrderRequest(userId, product.id(), 1), key);
                    return true;
                } catch (RuntimeException exception) {
                    return false;
                }
            });
        }

        List<Future<Boolean>> futures = calls.stream().map(executor::submit).toList();
        start.countDown();
        int successfulOrders = 0;
        for (Future<Boolean> future : futures) {
            if (future.get()) {
                successfulOrders++;
            }
        }
        executor.shutdown();

        ProductResponse finalProduct = productService.get(product.id());
        assertThat(successfulOrders).isEqualTo(10);
        assertThat(finalProduct.availableStock()).isZero();
        assertThat(finalProduct.reservedStock()).isEqualTo(10);
        assertThat(orderRepository.count()).isEqualTo(10);
    }

    private ProductResponse createActiveProduct(long stock) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return productService.create(new CreateProductRequest(
                "iPhone 17",
                new BigDecimal("100000.00"),
                stock,
                now.minusMinutes(5),
                now.plusHours(1)
        ));
    }

    private <T> T last(List<T> values) {
        assertThat(values).isNotEmpty();
        return values.get(values.size() - 1);
    }
}
