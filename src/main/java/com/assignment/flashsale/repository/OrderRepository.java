package com.assignment.flashsale.repository;

import com.assignment.flashsale.domain.OrderStatus;
import com.assignment.flashsale.domain.SaleOrder;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<SaleOrder, Long> {

    Optional<SaleOrder> findByOrderNumber(String orderNumber);

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from SaleOrder o join fetch o.product where o.orderNumber = :orderNumber")
    Optional<SaleOrder> findByOrderNumberForUpdate(@Param("orderNumber") String orderNumber);

    @Query("select o from SaleOrder o join fetch o.product where o.orderNumber = :orderNumber")
    Optional<SaleOrder> findByOrderNumberWithProduct(@Param("orderNumber") String orderNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from SaleOrder o join fetch o.product where o.status in :statuses and o.expiresAt <= :now")
    List<SaleOrder> findExpiredCandidatesForUpdate(
            @Param("statuses") Collection<OrderStatus> statuses,
            @Param("now") Instant now
    );
}
