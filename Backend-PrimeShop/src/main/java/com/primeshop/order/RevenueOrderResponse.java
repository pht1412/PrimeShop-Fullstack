package com.primeshop.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class RevenueOrderResponse {
    private Long orderId;
    private LocalDateTime deliveredAt;
    private BigDecimal revenue;
    private BigDecimal costOfGoods;
    private BigDecimal profit;
    private List<Item> items;

    public RevenueOrderResponse(Order order, LocalDateTime deliveredAt) {
        this.orderId = order.getId();
        this.deliveredAt = deliveredAt;
        this.revenue = order.getFinalAmount() != null ? order.getFinalAmount() : order.getTotalAmount();
        this.items = order.getOrderItems().stream()
            .map(item -> new Item(item.getProductName(), item.getQuantity(), item.getTotalPrice()))
            .toList();

        BigDecimal totalCost = BigDecimal.ZERO;
        for (OrderItem item : order.getOrderItems()) {
            if (item.getUnitCost() == null) {
                return;
            }
            totalCost = totalCost.add(item.getUnitCost().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        this.costOfGoods = totalCost;
        this.profit = revenue == null ? null : revenue.subtract(totalCost);
    }

    public record Item(String productName, Integer quantity, BigDecimal totalPrice) {}
}
