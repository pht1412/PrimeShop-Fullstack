package com.primeshop.admin;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.primeshop.order.OrderService;
import com.primeshop.order.RevenueOrderResponse;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/revenue")
@RequiredArgsConstructor
public class AdminRevenueController {
    private final OrderService orderService;

    @GetMapping("/orders")
    public List<RevenueOrderResponse> getRevenueOrders(
            @RequestParam int year,
            @RequestParam(required = false) Integer month) {
        return orderService.getOfficialRevenueOrders(year, month);
    }
}
