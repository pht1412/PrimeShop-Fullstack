package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.stock.ExportTransactionService;
import com.primeshop.stock.ExportTransaction;
import com.primeshop.stock.Revenue;
import com.primeshop.stock.RevenueRepo;
import com.primeshop.stock.RevenueService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RevenueServiceTest {
    @Mock
    private RevenueRepo revenueRepo;

    @Mock
    private ExportTransactionService exportTransactionService;

    @InjectMocks
    private RevenueService revenueService;

    @Test
    void monthlyCalculationRefreshesExportTotalsAndKeepsOrderTotals() {
        Revenue revenue = new Revenue();
        revenue.setPeriod("2026-11");
        revenue.setOrderRevenue(new BigDecimal("500.00"));
        revenue.setOrderProfit(new BigDecimal("120.00"));
        revenue.setExportRevenue(new BigDecimal("20.00"));
        revenue.setExportProfit(new BigDecimal("5.00"));

        LocalDateTime start = LocalDateTime.parse("2026-11-01T00:00:00");
        LocalDateTime end = LocalDateTime.parse("2026-11-30T23:59:59");
        when(exportTransactionService.getTotalRevenueByDateRange(start, end))
            .thenReturn(new BigDecimal("90.00"));
        when(exportTransactionService.getTotalProfitByDateRange(start, end))
            .thenReturn(new BigDecimal("30.00"));
        when(revenueRepo.findByPeriod("2026-11")).thenReturn(Optional.of(revenue));
        when(revenueRepo.save(revenue)).thenAnswer(invocation -> {
            Revenue saved = invocation.getArgument(0);
            saved.onUpdate();
            return saved;
        });

        Revenue result = revenueService.calculateMonthlyRevenue("2026-11");

        assertEquals(new BigDecimal("500.00"), result.getOrderRevenue());
        assertEquals(new BigDecimal("90.00"), result.getExportRevenue());
        assertEquals(new BigDecimal("590.00"), result.getTotalRevenue());
        assertEquals(new BigDecimal("150.00"), result.getTotalProfit());
        verify(revenueRepo).save(revenue);
    }

    @Test
    void totalQueriesReturnZeroWhenRepositoryHasNoAggregate() {
        when(revenueRepo.getTotalRevenueByYear("2026")).thenReturn(null);
        when(revenueRepo.getTotalProfitByYear("2026")).thenReturn(null);

        assertEquals(BigDecimal.ZERO, revenueService.getTotalRevenueByYear("2026"));
        assertEquals(BigDecimal.ZERO, revenueService.getTotalProfitByYear("2026"));
    }

    @Test
    void orderRevenueUpdateCreatesPeriodWhenMissing() {
        when(revenueRepo.findByPeriod("2026-12")).thenReturn(Optional.empty());
        when(revenueRepo.save(org.mockito.ArgumentMatchers.any(Revenue.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        Revenue result = revenueService.updateRevenueFromOrder(
            new BigDecimal("125.00"), new BigDecimal("25.00"), "2026-12");

        assertEquals("2026-12", result.getPeriod());
        assertEquals(new BigDecimal("125.00"), result.getOrderRevenue());
        assertEquals(new BigDecimal("25.00"), result.getOrderProfit());
        assertEquals(1, result.getOrderCount());
        assertEquals(new BigDecimal("125.00"), result.getTotalRevenue());
    }

    @Test
    void exportRevenueUpdateCreatesMonthlyRecord() {
        ExportTransaction transaction = new ExportTransaction();
        transaction.setExportDate(LocalDateTime.of(2026, 11, 20, 10, 0));
        transaction.setTotalRevenue(new BigDecimal("90.00"));
        transaction.setProfit(new BigDecimal("30.00"));
        when(revenueRepo.findByPeriod("2026-11")).thenReturn(Optional.empty());
        when(revenueRepo.save(org.mockito.ArgumentMatchers.any(Revenue.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        Revenue result = revenueService.updateRevenueFromExportTransaction(transaction);

        assertEquals("2026-11", result.getPeriod());
        assertEquals(new BigDecimal("90.00"), result.getExportRevenue());
        assertEquals(new BigDecimal("30.00"), result.getExportProfit());
        assertEquals(1, result.getExportCount());
    }

    @Test
    void revenueReadMethodsDelegateToRepository() {
        Revenue revenue = new Revenue();
        when(revenueRepo.findByPeriod("2026-11")).thenReturn(Optional.of(revenue));
        when(revenueRepo.findByPeriod("missing")).thenReturn(Optional.empty());
        when(revenueRepo.findByYear("2026")).thenReturn(List.of(revenue));
        when(revenueRepo.findAllOrderByPeriodDesc()).thenReturn(List.of(revenue));

        assertEquals(revenue, revenueService.getRevenueByPeriod("2026-11"));
        assertEquals(List.of(revenue), revenueService.getRevenueByYear("2026"));
        assertEquals(List.of(revenue), revenueService.getAllRevenueOrderByPeriod());
        assertNull(revenueService.getRevenueByPeriod("missing"));
    }
}
