package com.primeshop.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.primeshop.user.User;

public interface OrderRepo extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {
    Optional<Order> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    List<Order> findByUser(User user);

    List<Order> findBySellerId(Long sellerId);

    Order findByPaypalPaymentId(String paypalOrderId);

    @Query("SELECT COUNT(o) FROM Order o")
    Long countByOrder();

    // @Query("SELECT SUM(o.totalAmount) FROM Order o where o.createdAt between :startDate and :endDate and o.status = :DELIVERED")
    // BigDecimal getTotalIncome(Date startDate, Date endDate);

    @Query("SELECT SUM(o.totalAmount) FROM Order o where o.status in :statuses and o.user.id = :userId")
    BigDecimal getTotalPurchase(List<OrderStatus> statuses, Long userId);

    @Query("SELECT COUNT(o) FROM Order o where o.user.id = :userId")
    Long countByUser(Long userId);

    List<Order> findByStatus(OrderStatus status);
    
    List<Order> findByStatusIn(List<OrderStatus> statuses);

    @Query("""
        SELECT DISTINCT o FROM Order o
        JOIN FETCH o.orderItems item
        LEFT JOIN FETCH item.product
        WHERE o.seller.shopName = :shopName
          AND o.status IN :statuses
          AND EXISTS (
              SELECT tracking.id FROM DeliveryTracking tracking
              WHERE tracking.order = o
                AND tracking.status = :deliveredStatus
                AND tracking.timestamp >= :start
                AND tracking.timestamp < :end
          )
        ORDER BY o.createdAt DESC
        """)
    List<Order> findRevenueOrders(
        @Param("shopName") String shopName,
        @Param("statuses") List<OrderStatus> statuses,
        @Param("deliveredStatus") OrderStatus deliveredStatus,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end
    );
}
