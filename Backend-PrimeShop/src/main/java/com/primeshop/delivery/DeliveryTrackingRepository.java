package com.primeshop.delivery;

import org.springframework.data.jpa.repository.JpaRepository;

import com.primeshop.delivery.DeliveryTracking;
import com.primeshop.order.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;

public interface DeliveryTrackingRepository extends JpaRepository<DeliveryTracking, Long> {
    List<DeliveryTracking> findByOrderIdOrderByTimestampAsc(Long orderId);

    List<DeliveryTracking> findByOrderIdInAndStatusAndTimestampGreaterThanEqualAndTimestampLessThanOrderByTimestampDesc(
        List<Long> orderIds,
        OrderStatus status,
        LocalDateTime start,
        LocalDateTime end
    );
}