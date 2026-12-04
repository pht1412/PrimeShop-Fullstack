package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.delivery.DeliveryTracking;
import com.primeshop.delivery.DeliveryService;
import com.primeshop.delivery.DeliveryTrackingRepository;
import com.primeshop.order.Order;
import com.primeshop.order.OrderRepo;
import com.primeshop.order.OrderService;
import com.primeshop.order.OrderStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {
    @Mock
    private OrderRepo orderRepo;

    @Mock
    private DeliveryTrackingRepository trackingRepo;

    @Mock
    private OrderService orderService;

    @InjectMocks
    private DeliveryService deliveryService;

    @Test
    void rejectsNonDeliveryStatusWithoutQueryingOrders() {
        assertTrue(deliveryService.getOrdersForDeliveryUnit(OrderStatus.PENDING).isEmpty());

        verify(orderRepo, never()).findByStatusIn(org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void delegatesStatusChangesToOrderServiceWithPaymentConfirmation() {
        deliveryService.updateOrderStatus(15L, OrderStatus.DELIVERED, "Hanoi", "Received", true);

        verify(orderService).updateDeliveryOrderStatus(
            15L,
            OrderStatus.DELIVERED,
            "Hanoi",
            "Received",
            true
        );
    }

    @Test
    void deliveryStatsCountRelevantStatuses() {
        when(orderRepo.findAll()).thenReturn(List.of(
            order(OrderStatus.READY_TO_SHIP),
            order(OrderStatus.SHIPPED),
            order(OrderStatus.DELIVERED),
            order(OrderStatus.FAILED_DELIVERY),
            order(OrderStatus.DELIVERED_FAILED),
            order(OrderStatus.INVENTORY),
            order(OrderStatus.PENDING)
        ));

        Map<String, Object> stats = deliveryService.getDeliveryStats();

        assertEquals(7L, stats.get("total"));
        assertEquals(1L, stats.get("readyToShip"));
        assertEquals(1L, stats.get("shipped"));
        assertEquals(1L, stats.get("delivered"));
        assertEquals(2L, stats.get("failed"));
        assertEquals(1L, stats.get("inventory"));
    }

    @Test
    void dailyStatsFilterOrdersByCreationDateAndCalculateSuccessRate() {
        Order deliveredToday = order(OrderStatus.DELIVERED);
        deliveredToday.setCreatedAt(LocalDate.now().atStartOfDay());
        Order failedToday = order(OrderStatus.FAILED_DELIVERY);
        failedToday.setCreatedAt(LocalDate.now().atStartOfDay());
        Order deliveredYesterday = order(OrderStatus.DELIVERED);
        deliveredYesterday.setCreatedAt(LocalDate.now().minusDays(1).atStartOfDay());
        when(orderRepo.findAll()).thenReturn(List.of(deliveredToday, failedToday, deliveredYesterday));

        Map<String, Object> stats = deliveryService.getDailyStats();

        assertEquals(2, stats.get("totalOrdersToday"));
        assertEquals(1L, stats.get("deliveredToday"));
        assertEquals(1L, stats.get("failedToday"));
        assertEquals(50.0, stats.get("successRate"));
    }

    @Test
    void updatesEstimatedDeliveryDateAndSavesOrder() {
        Order order = order(OrderStatus.SHIPPED);
        when(orderRepo.findById(12L)).thenReturn(Optional.of(order));
        LocalDate deliveryDate = LocalDate.of(2026, 12, 12);

        deliveryService.updateEstimatedDeliveryDate(12L, deliveryDate);

        assertEquals(deliveryDate.atStartOfDay(), order.getEstimatedDeliveryDate());
        verify(orderRepo).save(order);
    }

    @Test
    void trackingHistoryIsReadInTimestampOrderFromRepository() {
        List<DeliveryTracking> history = List.of(new DeliveryTracking());
        when(trackingRepo.findByOrderIdOrderByTimestampAsc(12L)).thenReturn(history);

        assertEquals(history, deliveryService.getTrackingHistory(12L));
    }

    private Order order(OrderStatus status) {
        Order order = new Order();
        order.setStatus(status);
        return order;
    }
}
