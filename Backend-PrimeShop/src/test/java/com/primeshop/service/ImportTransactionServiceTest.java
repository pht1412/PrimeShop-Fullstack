package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.primeshop.product.Product;
import com.primeshop.product.ProductRepo;
import com.primeshop.stock.ImportTransaction;
import com.primeshop.stock.ImportTransactionRepo;
import com.primeshop.stock.ImportTransactionRequest;
import com.primeshop.stock.ImportTransactionService;
import com.primeshop.seller.SellerProfile;

@ExtendWith(MockitoExtension.class)
class ImportTransactionServiceTest {
    @Mock private ImportTransactionRepo importTransactionRepo;
    @Mock private ProductRepo productRepo;

    private ImportTransactionService importTransactionService;

    @BeforeEach
    void setUp() {
        importTransactionService = new ImportTransactionService();
        ReflectionTestUtils.setField(importTransactionService, "importTransactionRepo", importTransactionRepo);
        ReflectionTestUtils.setField(importTransactionService, "productRepo", productRepo);
    }

    @Test
    void importRecalculatesWeightedAverageCost() {
        Product product = new Product();
        product.setId(5L);
        product.setStock(3);
        product.setUnitCost(new BigDecimal("100.00"));
        product.setSeller(SellerProfile.builder().shopName(SellerProfile.OFFICIAL_SHOP_NAME).build());
        when(productRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(product));
        when(importTransactionRepo.save(org.mockito.ArgumentMatchers.any(ImportTransaction.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        importTransactionService.createImportTransaction(request(1, "200.00"));

        assertEquals(4, product.getStock());
        assertEquals(0, new BigDecimal("125.00").compareTo(product.getUnitCost()));
        verify(productRepo).save(product);
    }

    @Test
    void importDoesNotPretendLegacyStockHasKnownCost() {
        Product product = new Product();
        product.setId(5L);
        product.setStock(3);
        product.setUnitCost(null);
        product.setSeller(SellerProfile.builder().shopName(SellerProfile.OFFICIAL_SHOP_NAME).build());
        when(productRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(product));
        when(importTransactionRepo.save(org.mockito.ArgumentMatchers.any(ImportTransaction.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        importTransactionService.createImportTransaction(request(2, "200.00"));

        assertEquals(5, product.getStock());
        org.junit.jupiter.api.Assertions.assertNull(product.getUnitCost());
    }

    @Test
    void importRejectsNonOfficialProducts() {
        Product product = new Product();
        product.setId(5L);
        product.setSeller(SellerProfile.builder().shopName("Other shop").build());
        when(productRepo.findByIdForUpdate(5L)).thenReturn(Optional.of(product));

        org.junit.jupiter.api.Assertions.assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> importTransactionService.createImportTransaction(request(1, "200.00"))
        );
    }

    private ImportTransactionRequest request(int quantity, String unitCost) {
        ImportTransactionRequest request = new ImportTransactionRequest();
        request.setProductId(5L);
        request.setQuantity(quantity);
        request.setUnitCost(new BigDecimal(unitCost));
        return request;
    }
}
