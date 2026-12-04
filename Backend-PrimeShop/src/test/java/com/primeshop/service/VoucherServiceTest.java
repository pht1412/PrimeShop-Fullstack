package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.cart.Cart;
import com.primeshop.cart.CartRepo;
import com.primeshop.cart.CartItem;
import com.primeshop.voucher.Voucher;
import com.primeshop.voucher.VoucherRepository;
import com.primeshop.voucher.VoucherService;
import com.primeshop.voucher.VoucherValidationResult;
import com.primeshop.user.User;
import java.math.BigDecimal;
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
class VoucherServiceTest {
    @Mock
    private VoucherRepository voucherRepo;

    @Mock
    private CartRepo cartRepo;

    @InjectMocks
    private VoucherService voucherService;

    @Test
    void lookupAndListingMethodsDelegateToRepositories() {
        Voucher voucher = validVoucher();
        when(voucherRepo.findById(4L)).thenReturn(Optional.of(voucher));
        when(voucherRepo.findByCode("TEST10")).thenReturn(Optional.of(voucher));
        when(voucherRepo.findByCodeAndIsActiveTrue("TEST10")).thenReturn(Optional.of(voucher));
        when(voucherRepo.isValidVoucher(
            org.mockito.ArgumentMatchers.eq("TEST10"),
            org.mockito.ArgumentMatchers.any(LocalDateTime.class),
            org.mockito.ArgumentMatchers.eq(100.0)
        )).thenReturn(true);
        when(voucherRepo.findByIsActiveTrue()).thenReturn(List.of(voucher));
        when(voucherRepo.findValidVouchersForOrder(
            org.mockito.ArgumentMatchers.any(LocalDateTime.class),
            org.mockito.ArgumentMatchers.eq(100.0)
        )).thenReturn(List.of(voucher));
        when(voucherRepo.findByDiscountTypeAndIsActiveTrue(Voucher.DiscountType.PERCENT))
            .thenReturn(List.of(voucher));
        when(voucherRepo.findAll()).thenReturn(List.of(voucher));
        when(voucherRepo.count()).thenReturn(1L);
        when(voucherRepo.findByUserId(7L)).thenReturn(List.of(voucher));
        when(voucherRepo.save(voucher)).thenReturn(voucher);
        when(voucherRepo.saveAndFlush(voucher)).thenReturn(voucher);

        assertEquals(Optional.of(voucher), voucherService.findById(4L));
        assertEquals(Optional.of(voucher), voucherService.findByCode("TEST10"));
        assertEquals(Optional.of(voucher), voucherService.findValidVoucherByCode("TEST10"));
        assertTrue(voucherService.isValidVoucherForOrder("TEST10", 100.0));
        assertEquals(10.0, voucherService.calculateDiscount("TEST10", 100.0));
        assertEquals(List.of(voucher), voucherService.getAllActiveVouchers());
        assertEquals(List.of(voucher), voucherService.getValidVouchersForOrder(100.0));
        assertEquals(List.of(voucher), voucherService.getVouchersByDiscountType(Voucher.DiscountType.PERCENT));
        assertEquals(List.of(voucher), voucherService.getAllVouchers());
        assertEquals(1L, voucherService.countAllVouchers());
        assertEquals(voucher, voucherService.save(voucher));
        assertEquals(voucher, voucherService.saveAndFlush(voucher));
        assertEquals(List.of(voucher), voucherService.getVouchersByUserId(7L));
    }

    @Test
    void useVoucherIncrementsUsageOnlyForValidVoucher() {
        Voucher voucher = validVoucher();
        voucher.setId(4L);
        voucher.setCurrentUsage(0);
        voucher.setMaxUsage(2);
        when(voucherRepo.findById(4L)).thenReturn(Optional.of(voucher));
        when(voucherRepo.save(voucher)).thenReturn(voucher);

        assertTrue(voucherService.useVoucher(4L));

        assertEquals(1, voucher.getCurrentUsage());
        verify(voucherRepo).save(voucher);
    }

    @Test
    void useVoucherDoesNotPersistWhenUsageLimitIsReached() {
        Voucher voucher = validVoucher();
        voucher.setId(4L);
        voucher.setCurrentUsage(2);
        voucher.setMaxUsage(2);
        when(voucherRepo.findById(4L)).thenReturn(Optional.of(voucher));

        assertFalse(voucherService.useVoucher(4L));

        verify(voucherRepo, never()).save(voucher);
    }

    @Test
    void useVoucherByCodeIncrementsUsageOnlyWhenVoucherIsValid() {
        Voucher voucher = validVoucher();
        voucher.setCurrentUsage(0);
        voucher.setMaxUsage(3);
        when(voucherRepo.findByCodeAndIsActiveTrue("TEST10")).thenReturn(Optional.of(voucher));
        when(voucherRepo.save(voucher)).thenReturn(voucher);

        assertTrue(voucherService.useVoucherByCode("TEST10"));
        assertEquals(1, voucher.getCurrentUsage());
        verify(voucherRepo).save(voucher);

        voucher.setCurrentUsage(3);
        assertFalse(voucherService.useVoucherByCode("TEST10"));
    }

    @Test
    void createsVoucherOnlyWhenCodeAndRulesAreValid() {
        Voucher voucher = validVoucher();
        voucher.setMaxUsage(10);
        when(voucherRepo.findByCode("TEST10")).thenReturn(Optional.empty());
        when(voucherRepo.save(voucher)).thenReturn(voucher);

        assertEquals(voucher, voucherService.createVoucher(voucher));
        verify(voucherRepo).save(voucher);
    }

    @Test
    void rejectsDuplicateVoucherCode() {
        Voucher voucher = validVoucher();
        when(voucherRepo.findByCode("TEST10")).thenReturn(Optional.of(validVoucher()));

        assertThrows(IllegalArgumentException.class, () -> voucherService.createVoucher(voucher));

        verify(voucherRepo, never()).save(voucher);
    }

    @Test
    void rejectsInvalidVoucherDateDiscountAndUsageValues() {
        Voucher invalidDates = validVoucher();
        invalidDates.setEndDate(LocalDateTime.now().minusDays(2));
        invalidDates.setMaxUsage(1);
        when(voucherRepo.findByCode("TEST10")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> voucherService.createVoucher(invalidDates));

        Voucher invalidDiscount = validVoucher();
        invalidDiscount.setDiscountValue(0.0);
        invalidDiscount.setMaxUsage(1);
        assertThrows(IllegalArgumentException.class, () -> voucherService.createVoucher(invalidDiscount));

        Voucher invalidUsage = validVoucher();
        invalidUsage.setMaxUsage(0);
        assertThrows(IllegalArgumentException.class, () -> voucherService.createVoucher(invalidUsage));
    }

    @Test
    void updatesExistingVoucherFieldsAndRejectsMissingVoucher() {
        Voucher existing = validVoucher();
        existing.setId(4L);
        Voucher details = validVoucher();
        details.setCode("UPDATED");
        details.setDiscountType(Voucher.DiscountType.FIXED);
        details.setDiscountValue(25.0);
        details.setMinOrderValue(100.0);
        details.setMaxUsage(20);
        details.setIsActive(false);
        when(voucherRepo.findById(4L)).thenReturn(Optional.of(existing));
        when(voucherRepo.save(existing)).thenReturn(existing);

        Voucher updated = voucherService.updateVoucher(4L, details);

        assertEquals("UPDATED", updated.getCode());
        assertEquals(Voucher.DiscountType.FIXED, updated.getDiscountType());
        assertEquals(25.0, updated.getDiscountValue());
        assertEquals(100.0, updated.getMinOrderValue());
        assertEquals(20, updated.getMaxUsage());
        assertFalse(updated.getIsActive());
        assertThrows(IllegalArgumentException.class, () -> voucherService.updateVoucher(99L, details));
    }

    @Test
    void deactivatesVoucherAndReturnsFalseWhenNotFound() {
        Voucher voucher = validVoucher();
        when(voucherRepo.findById(4L)).thenReturn(Optional.of(voucher));
        when(voucherRepo.findById(99L)).thenReturn(Optional.empty());
        when(voucherRepo.save(voucher)).thenReturn(voucher);

        assertTrue(voucherService.deactivateVoucher(4L));
        assertFalse(voucher.getIsActive());
        assertFalse(voucherService.deactivateVoucher(99L));
        assertThrows(IllegalArgumentException.class, () -> voucherService.unactivateVoucher(99L));
    }

    @Test
    void returnsVoucherStatisticsAndExpiryState() {
        Voucher voucher = validVoucher();
        voucher.setMaxUsage(10);
        voucher.setCurrentUsage(8);
        when(voucherRepo.findVouchersNearUsageLimit()).thenReturn(List.of(voucher));
        when(voucherRepo.countByIsActiveTrue()).thenReturn(3L);
        when(voucherRepo.countExpiringSoon(
            org.mockito.ArgumentMatchers.any(LocalDateTime.class),
            org.mockito.ArgumentMatchers.any(LocalDateTime.class)
        )).thenReturn(1L);
        when(voucherRepo.findByCode("TEST10")).thenReturn(Optional.of(voucher));
        when(voucherRepo.findByCode("EXPIRED")).thenReturn(Optional.empty());

        var statistics = voucherService.getVoucherStatistics();

        assertEquals(3L, statistics.getTotalActiveVouchers());
        assertEquals(1L, statistics.getExpiringSoonCount());
        assertEquals(1, statistics.getNearUsageLimitVouchers().size());
        assertFalse(voucherService.isVoucherExpired("TEST10"));
        assertTrue(voucherService.isVoucherExpired("EXPIRED"));
    }

    @Test
    void appliesFixedVoucherToCartAndCapsDiscountAtCartTotal() {
        Cart cart = cartWithItemTotal("100.00");
        Voucher voucher = validVoucher();
        voucher.setDiscountType(Voucher.DiscountType.FIXED);
        voucher.setDiscountValue(150.0);
        when(cartRepo.findById(9L)).thenReturn(Optional.of(cart));
        when(voucherRepo.findByCode("TEST10")).thenReturn(Optional.of(voucher));
        when(cartRepo.save(cart)).thenReturn(cart);

        Cart updated = voucherService.applyVoucherToCart(9L, "TEST10");

        assertEquals(new BigDecimal("100.0"), updated.getDiscount());
        assertEquals(0, BigDecimal.ZERO.compareTo(updated.getFinalAmount()));
        assertEquals(List.of(voucher), updated.getVouchers());
        verify(cartRepo).save(cart);
    }

    @Test
    void applyVoucherToCartRejectsInvalidVoucherConditions() {
        Cart cart = cartWithItemTotal("100.00");
        when(cartRepo.findById(9L)).thenReturn(Optional.of(cart));
        when(voucherRepo.findByCode("MISSING")).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> voucherService.applyVoucherToCart(9L, "MISSING"));

        Voucher inactive = validVoucher();
        inactive.setIsActive(false);
        when(voucherRepo.findByCode("INACTIVE")).thenReturn(Optional.of(inactive));
        assertThrows(RuntimeException.class, () -> voucherService.applyVoucherToCart(9L, "INACTIVE"));

        Voucher expired = validVoucher();
        expired.setEndDate(LocalDateTime.now().minusDays(1));
        when(voucherRepo.findByCode("EXPIRED")).thenReturn(Optional.of(expired));
        assertThrows(RuntimeException.class, () -> voucherService.applyVoucherToCart(9L, "EXPIRED"));

        Voucher minOrder = validVoucher();
        minOrder.setMinOrderValue(200.0);
        when(voucherRepo.findByCode("MIN")).thenReturn(Optional.of(minOrder));
        assertThrows(RuntimeException.class, () -> voucherService.applyVoucherToCart(9L, "MIN"));
    }

    @Test
    void removesVoucherAndResetsCartDiscount() {
        Cart cart = cartWithItemTotal("75.00");
        cart.setVouchers(List.of(validVoucher()));
        cart.setTotalPrice(new BigDecimal("75.00"));
        cart.setDiscount(new BigDecimal("15.00"));
        cart.setFinalAmount(new BigDecimal("60.00"));
        when(cartRepo.findById(9L)).thenReturn(Optional.of(cart));
        when(cartRepo.save(cart)).thenReturn(cart);

        Cart updated = voucherService.removeVoucherFromCart(9L);

        assertNull(updated.getVouchers());
        assertEquals(BigDecimal.ZERO, updated.getDiscount());
        assertEquals(new BigDecimal("75.00"), updated.getFinalAmount());
        verify(cartRepo).save(cart);
    }

    @Test
    void validatesSingleVoucherAndReturnsFailureReasons() {
        when(voucherRepo.findByCodeAndIsActiveTrue("MISSING")).thenReturn(Optional.empty());
        Voucher belowMinimumVoucher = validVoucher();
        belowMinimumVoucher.setMinOrderValue(200.0);
        when(voucherRepo.findByCodeAndIsActiveTrue("MIN")).thenReturn(Optional.of(belowMinimumVoucher));
        Voucher voucher = validVoucher();
        when(voucherRepo.findByCodeAndIsActiveTrue("VALID")).thenReturn(Optional.of(voucher));

        VoucherValidationResult missing = voucherService.validateVoucherWithDetails("MISSING", 100.0);
        VoucherValidationResult belowMinimum = voucherService.validateVoucherWithDetails("MIN", 100.0);
        VoucherValidationResult valid = voucherService.validateVoucherWithDetails("VALID", 100.0);

        assertFalse(missing.isValid());
        assertFalse(belowMinimum.isValid());
        assertTrue(valid.isValid());
        assertEquals(10.0, valid.getDiscountAmount());
        assertEquals(voucher, valid.getVoucher());
    }

    @Test
    void processesMultipleVoucherCodesAndReportsIndividualUseResults() {
        Voucher voucher = validVoucher();
        voucher.setCurrentUsage(0);
        voucher.setMaxUsage(2);
        when(voucherRepo.findByCodeAndIsActiveTrue("TEST10")).thenReturn(Optional.of(voucher));
        when(voucherRepo.findByCodeAndIsActiveTrue("MISSING")).thenReturn(Optional.empty());
        when(voucherRepo.save(voucher)).thenReturn(voucher);
        when(voucherRepo.saveAndFlush(voucher)).thenReturn(voucher);

        Map<String, Boolean> usage = voucherService.useVouchersByCodes(List.of("TEST10", "MISSING"));
        List<Voucher> processed = voucherService.processVouchersForOrder(
            List.of(" ", " TEST10 "),
            100.0
        );

        assertEquals(Boolean.TRUE, usage.get("TEST10"));
        assertEquals(Boolean.FALSE, usage.get("MISSING"));
        assertEquals(List.of(voucher), processed);
        assertEquals(2, voucher.getCurrentUsage());
        assertTrue(voucherService.processVouchersForOrder(null, 100.0).isEmpty());
    }

    @Test
    void processVouchersRejectsMissingInvalidExhaustedAndIneligibleCodes() {
        Voucher inactive = validVoucher();
        inactive.setIsActive(false);
        Voucher exhausted = validVoucher();
        exhausted.setCurrentUsage(2);
        exhausted.setMaxUsage(2);
        Voucher belowMinimum = validVoucher();
        belowMinimum.setMinOrderValue(500.0);
        when(voucherRepo.findByCodeAndIsActiveTrue("MISSING")).thenReturn(Optional.empty());
        when(voucherRepo.findByCodeAndIsActiveTrue("INVALID")).thenReturn(Optional.of(inactive));
        when(voucherRepo.findByCodeAndIsActiveTrue("EXHAUSTED")).thenReturn(Optional.of(exhausted));
        when(voucherRepo.findByCodeAndIsActiveTrue("MIN")).thenReturn(Optional.of(belowMinimum));

        assertThrows(RuntimeException.class,
            () -> voucherService.processVouchersForOrder(List.of("MISSING"), 100.0));
        assertThrows(RuntimeException.class,
            () -> voucherService.processVouchersForOrder(List.of("INVALID"), 100.0));
        assertThrows(RuntimeException.class,
            () -> voucherService.processVouchersForOrder(List.of("EXHAUSTED"), 100.0));
        assertThrows(RuntimeException.class,
            () -> voucherService.processVouchersForOrder(List.of("MIN"), 100.0));
    }

    @Test
    void validatesMultipleVouchersAndAppliesOnlyEligibleDiscounts() {
        Voucher valid = validVoucher();
        Voucher tooSmall = validVoucher();
        tooSmall.setMinOrderValue(500.0);
        when(voucherRepo.findByCodeAndIsActiveTrue("VALID")).thenReturn(Optional.of(valid));
        when(voucherRepo.findByCodeAndIsActiveTrue("MIN")).thenReturn(Optional.of(tooSmall));
        when(voucherRepo.findByCodeAndIsActiveTrue("MISSING")).thenReturn(Optional.empty());

        VoucherValidationResult result = voucherService.validateMultipleVouchers(
            List.of("VALID", "MIN", "MISSING", " "),
            100.0
        );

        assertFalse(result.isValid());
        assertEquals(10.0, result.getDiscountAmount());
        assertEquals(List.of(valid), result.getVouchers());

        Cart cart = new Cart(new User());
        cart.setTotalPrice(new BigDecimal("100.00"));
        when(cartRepo.findById(10L)).thenReturn(Optional.of(cart));
        when(voucherRepo.findAllByCodeIn(List.of("VALID", "MIN", "MISSING")))
            .thenReturn(List.of(valid, tooSmall));
        when(cartRepo.save(cart)).thenReturn(cart);

        Cart updated = voucherService.applyVouchersToCart(10L, List.of("VALID", "MIN", "MISSING"));

        assertEquals(new BigDecimal("10.0"), updated.getDiscount());
        assertEquals(new BigDecimal("90.00"), updated.getFinalAmount());
        assertEquals(List.of(valid, tooSmall), updated.getVouchers());
    }

    @Test
    void createsMinigameVoucherForRequestedUser() {
        when(voucherRepo.save(org.mockito.ArgumentMatchers.any(Voucher.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        Voucher voucher = voucherService.createMinigameVoucherForUser(7L);

        assertTrue(voucher.getCode().matches("MINIGAME-[A-F0-9]{8}"));
        assertEquals(Voucher.DiscountType.FIXED, voucher.getDiscountType());
        assertEquals(50000.0, voucher.getDiscountValue());
        assertEquals(200000.0, voucher.getMinOrderValue());
        assertEquals(7L, voucher.getUserId());
        assertTrue(voucher.getIsActive());
        assertNotNull(voucher.getStartDate());
        assertNotNull(voucher.getEndDate());
    }

    @Test
    void unactivatesExistingVoucher() {
        Voucher voucher = validVoucher();
        when(voucherRepo.findById(4L)).thenReturn(Optional.of(voucher));
        when(voucherRepo.save(voucher)).thenReturn(voucher);

        assertEquals(voucher, voucherService.unactivateVoucher(4L));
        assertFalse(voucher.getIsActive());
    }

    private Voucher validVoucher() {
        Voucher voucher = new Voucher();
        voucher.setCode("TEST10");
        voucher.setDiscountType(Voucher.DiscountType.PERCENT);
        voucher.setDiscountValue(10.0);
        voucher.setIsActive(true);
        voucher.setStartDate(LocalDateTime.now().minusDays(1));
        voucher.setEndDate(LocalDateTime.now().plusDays(1));
        return voucher;
    }

    private Cart cartWithItemTotal(String total) {
        Cart cart = new Cart(new User());
        CartItem item = new CartItem();
        item.setTotalPrice(new BigDecimal(total));
        cart.setCartItems(List.of(item));
        return cart;
    }
}
