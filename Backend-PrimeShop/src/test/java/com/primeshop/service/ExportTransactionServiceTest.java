package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.product.Product;
import com.primeshop.product.ProductRepo;
import com.primeshop.stock.ExportTransaction;
import com.primeshop.stock.ExportTransactionRepo;
import com.primeshop.stock.ExportTransactionRequest;
import com.primeshop.stock.ExportTransactionService;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExportTransactionServiceTest {
    @Mock
    private ExportTransactionRepo exportTransactionRepo;

    @Mock
    private ProductRepo productRepo;

    @InjectMocks
    private ExportTransactionService exportTransactionService;

    @Test
    void creatingExportUpdatesStockAndSoldQuantity() {
        Product product = new Product();
        product.setId(5L);
        product.setStock(8);
        product.setSold(3);
        when(productRepo.findById(5L)).thenReturn(Optional.of(product));
        when(exportTransactionRepo.save(any(ExportTransaction.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        exportTransactionService.createExportTransaction(request(2));

        assertEquals(6, product.getStock());
        assertEquals(5, product.getSold());
        verify(productRepo).save(product);
        ArgumentCaptor<ExportTransaction> transactionCaptor =
            ArgumentCaptor.forClass(ExportTransaction.class);
        verify(exportTransactionRepo).save(transactionCaptor.capture());
        assertEquals(product, transactionCaptor.getValue().getProduct());
        assertEquals(2, transactionCaptor.getValue().getQuantity());
        assertEquals(new BigDecimal("120.00"), transactionCaptor.getValue().getUnitPrice());
    }

    @Test
    void rejectsExportThatExceedsAvailableStock() {
        Product product = new Product();
        product.setId(5L);
        product.setStock(1);
        when(productRepo.findById(5L)).thenReturn(Optional.of(product));

        assertThrows(
            RuntimeException.class,
            () -> exportTransactionService.createExportTransaction(request(2))
        );

        verify(exportTransactionRepo, never()).save(any(ExportTransaction.class));
        verify(productRepo, never()).save(product);
    }

    private ExportTransactionRequest request(int quantity) {
        return new ExportTransactionRequest(
            5L,
            quantity,
            new BigDecimal("120.00"),
            new BigDecimal("80.00"),
            "Customer",
            "INV-5",
            null,
            null
        );
    }
}
