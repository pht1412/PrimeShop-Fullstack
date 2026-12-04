package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.shipping.CartItemInfo;
import com.primeshop.shipping.ShippingAddress;
import com.primeshop.shipping.ShippingPreviewResponse;
import com.primeshop.shipping.ShippingService;
import com.primeshop.shipping.ShippingZone;
import com.primeshop.voucher.Voucher;
import com.primeshop.voucher.VoucherRepository;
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
class ShippingServiceTest {
    @Mock
    private VoucherRepository voucherRepository;

    @InjectMocks
    private ShippingService shippingService;

    @Test
    void calculatesInnerCityFeeAndExtraItemsSurcharge() {
        ShippingPreviewResponse response = shippingService.calculateShippingFee(
            address("TPHCM", "Quận 1"),
            List.of(item(6)),
            new BigDecimal("100000"),
            null
        );

        assertEquals(ShippingZone.HCMC_INNER, response.getShippingZone());
        assertEquals(new BigDecimal("30000"), response.getShippingFee());
        assertEquals(new BigDecimal("30000"), response.getFinalShippingFee());
        assertFalse(response.isFreeShipping());
        verify(voucherRepository, never()).findByCode(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void waivesShippingWhenSubtotalReachesFreeShippingThreshold() {
        ShippingPreviewResponse response = shippingService.calculateShippingFee(
            address("Hà Nội", "Cầu Giấy"),
            List.of(item(1)),
            new BigDecimal("2000000"),
            null
        );

        assertEquals(ShippingZone.OTHER_PROVINCES, response.getShippingZone());
        assertEquals(new BigDecimal("50000"), response.getShippingFee());
        assertEquals(new BigDecimal("50000"), response.getShippingDiscount());
        assertEquals(BigDecimal.ZERO, response.getFinalShippingFee());
        assertTrue(response.isFreeShipping());
        verify(voucherRepository, never()).findByCode(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void appliesValidFixedVoucherWhenMinimumOrderIsMet() {
        Voucher voucher = new Voucher();
        voucher.setCode("FREESHIP");
        voucher.setDiscountType(Voucher.DiscountType.FIXED);
        voucher.setIsActive(true);
        voucher.setStartDate(LocalDateTime.now().minusDays(1));
        voucher.setEndDate(LocalDateTime.now().plusDays(1));
        voucher.setMinOrderValue(50000.0);
        when(voucherRepository.findByCode("FREESHIP")).thenReturn(Optional.of(voucher));

        ShippingPreviewResponse response = shippingService.calculateShippingFee(
            address("Hà Nội", "Đống Đa"),
            List.of(item(1)),
            new BigDecimal("50000"),
            " FREESHIP "
        );

        assertTrue(response.isFreeShipping());
        assertEquals("Mã giảm giá FREESHIP", response.getFreeShippingReason());
        assertEquals(BigDecimal.ZERO, response.getFinalShippingFee());
        verify(voucherRepository).findByCode("FREESHIP");
    }

    private ShippingAddress address(String province, String district) {
        ShippingAddress address = new ShippingAddress();
        address.setProvince(province);
        address.setDistrict(district);
        return address;
    }

    private CartItemInfo item(int quantity) {
        CartItemInfo item = new CartItemInfo();
        item.setQuantity(quantity);
        return item;
    }
}
