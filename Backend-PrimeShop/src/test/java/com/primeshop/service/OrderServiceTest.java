package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import com.primeshop.cart.Cart;
import com.primeshop.cart.CartItem;
import com.primeshop.cart.CartItemRepo;
import com.primeshop.cart.CartRepo;
import com.primeshop.delivery.DeliveryTracking;
import com.primeshop.delivery.DeliveryTrackingRepository;
import com.primeshop.order.Order;
import com.primeshop.order.OrderItem;
import com.primeshop.order.OrderRepo;
import com.primeshop.order.OrderRequest;
import com.primeshop.order.OrderResponse;
import com.primeshop.order.OrderService;
import com.primeshop.order.OrderStatus;
import com.primeshop.order.PaymentStatus;
import com.primeshop.order.RevenueOrderResponse;
import com.primeshop.product.Product;
import com.primeshop.product.ProductRepo;
import com.primeshop.seller.SellerProfile;
import com.primeshop.seller.SellerRepo;
import com.primeshop.stock.RevenueService;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import com.primeshop.voucher.Voucher;
import com.primeshop.voucher.VoucherService;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock private UserRepo userRepo;
    @Mock private CartRepo cartRepo;
    @Mock private CartItemRepo cartItemRepo;
    @Mock private ProductRepo productRepo;
    @Mock private OrderRepo orderRepo;
    @Mock private RevenueService revenueService;
    @Mock private SellerRepo sellerRepo;
    @Mock private VoucherService voucherService;
    @Mock private DeliveryTrackingRepository trackingRepo;
    private OrderService orderService;

    private User buyer;
    private Cart cart;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepo);
        ReflectionTestUtils.setField(orderService, "userRepo", userRepo);
        ReflectionTestUtils.setField(orderService, "cartRepo", cartRepo);
        ReflectionTestUtils.setField(orderService, "cartItemRepo", cartItemRepo);
        ReflectionTestUtils.setField(orderService, "productRepo", productRepo);
        ReflectionTestUtils.setField(orderService, "orderRepo", orderRepo);
        ReflectionTestUtils.setField(orderService, "revenueService", revenueService);
        ReflectionTestUtils.setField(orderService, "sellerRepo", sellerRepo);
        ReflectionTestUtils.setField(orderService, "voucherService", voucherService);
        ReflectionTestUtils.setField(orderService, "trackingRepo", trackingRepo);
        lenient().when(orderRepo.findByIdForUpdate(org.mockito.ArgumentMatchers.anyLong()))
            .thenAnswer(invocation -> orderRepo.findById(invocation.getArgument(0)));
        lenient().when(productRepo.findByIdForUpdate(org.mockito.ArgumentMatchers.anyLong()))
            .thenAnswer(invocation -> {
                List<CartItem> cartItems = cartItemRepo.findByCart(cart);
                if (cartItems == null) {
                    return Optional.empty();
                }
                Long productId = invocation.getArgument(0);
                return cartItems.stream()
                    .map(CartItem::getProduct)
                    .filter(product -> product.getId().equals(productId))
                    .findFirst();
            });

        buyer = new User();
        buyer.setId(1L);
        buyer.setUsername("buyer");
        buyer.setRoles(new HashSet<>());
        cart = new Cart(buyer);

        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("buyer", "password", List.of())
        );
        lenient().when(userRepo.findByUsername("buyer")).thenReturn(Optional.of(buyer));
        lenient().when(cartRepo.findByUser(buyer)).thenReturn(Optional.of(cart));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createOrderSplitsItemsBySellerAndSetsRequiredSellerRelation() {
        List<CartItem> items = List.of(
            cartItem(product(10L, "Seller A", 2L), 1, "100.00"),
            cartItem(product(11L, SellerProfile.OFFICIAL_SHOP_NAME, 3L), 2, "200.00")
        );
        when(cartItemRepo.findByCart(cart)).thenReturn(items);
        when(orderRepo.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        List<OrderResponse> orders = orderService.createOrder(validRequest());

        assertEquals(2, orders.size());
        assertEquals(10L, orders.get(0).getSellerId());
        assertEquals(11L, orders.get(1).getSellerId());
        assertEquals(Order.PaymentType.CASH, orders.get(0).getPaymentType());
        assertEquals(PaymentStatus.PENDING, orders.get(0).getPaymentStatus());
        verify(orderRepo, times(2)).save(any(Order.class));
        verify(cartItemRepo).deleteAll(items);
    }

    @Test
    void createOrderClearsCartVouchersAndDiscountAfterSuccessfulCheckout() {
        List<CartItem> items = List.of(cartItem(product(10L, "Seller A", 2L), 1, "100.00"));
        Voucher voucher = new Voucher();
        voucher.setCode("MINIGAME-12345678");
        cart.setVouchers(List.of(voucher));
        cart.setDiscount(new BigDecimal("50.00"));
        cart.setTotalPrice(new BigDecimal("50.00"));
        when(cartItemRepo.findByCart(cart)).thenReturn(items);
        when(orderRepo.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(voucherService.processVouchersForOrder(any(), any())).thenReturn(List.of(voucher));

        orderService.createOrder(validRequest());

        assertEquals(List.of(), cart.getVouchers());
        assertEquals(BigDecimal.ZERO, cart.getDiscount());
        assertEquals(BigDecimal.ZERO, cart.getTotalPrice());
        assertEquals(BigDecimal.ZERO, cart.getFinalAmount());
        verify(cartRepo).save(cart);
    }

    @Test
    void createOrderRejectsOfficialProductsWithoutCost() {
        Product product = product(11L, SellerProfile.OFFICIAL_SHOP_NAME, 3L);
        product.setUnitCost(null);
        when(cartItemRepo.findByCart(cart)).thenReturn(List.of(cartItem(product, 1, "100.00")));

        assertThrows(ResponseStatusException.class, () -> orderService.createOrder(validRequest()));
    }

    @Test
    void createOrderRejectsTheSellerBuyingTheirOwnC2CProduct() {
        CartItem ownProduct = cartItem(product(10L, "My Shop", buyer.getId()), 1, "100.00");
        when(cartItemRepo.findByCart(cart)).thenReturn(List.of(ownProduct));

        assertThrows(ResponseStatusException.class, () -> orderService.createOrder(validRequest()));
    }

    @Test
    void codOrderCanStartProcessingBeforePaymentAndRecordsTheTransition() {
        Order order = order(99L, OrderStatus.CONFIRMED, Order.PaymentType.CASH);
        when(orderRepo.findById(99L)).thenReturn(Optional.of(order));
        when(orderRepo.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.updateOrderStatus(99L, OrderStatus.PROCESSING);

        assertEquals(OrderStatus.PROCESSING, response.getOrderStatus());
        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        verify(trackingRepo).save(any(DeliveryTracking.class));
    }

    @Test
    void rejectsSkippingOrderWorkflowSteps() {
        Order order = order(99L, OrderStatus.PENDING, Order.PaymentType.CASH);
        when(orderRepo.findById(99L)).thenReturn(Optional.of(order));

        assertThrows(
                ResponseStatusException.class,
                () -> orderService.updateOrderStatus(99L, OrderStatus.DELIVERED));
        verify(orderRepo, never()).save(any(Order.class));
        verify(trackingRepo, never()).save(any(DeliveryTracking.class));
    }

    @Test
    void codDeliveryCannotCompleteUntilPaymentIsCollected() {
        Order order = order(99L, OrderStatus.SHIPPED, Order.PaymentType.CASH);
        when(orderRepo.findById(99L)).thenReturn(Optional.of(order));
        when(orderRepo.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(
                ResponseStatusException.class,
                () -> orderService.updateDeliveryOrderStatus(
                        99L, OrderStatus.DELIVERED, null, null, false));

        OrderResponse response = orderService.updateDeliveryOrderStatus(
                99L, OrderStatus.DELIVERED, "Hà Nội", null, true);

        assertEquals(OrderStatus.DELIVERED, response.getOrderStatus());
        assertEquals(PaymentStatus.PAID, response.getPaymentStatus());
        assertFalse(response.getAllowedNextStatuses().isEmpty());
        assertEquals(List.of(OrderStatus.COMPLETED), response.getAllowedNextStatuses());
        assertEquals(List.of(), response.getAllowedDeliveryStatuses());
    }

    @Test
    void successfulDeliveryIncrementsSoldAndRecordsNetRevenueOnlyOnce() {
        Order order = order(99L, OrderStatus.SHIPPED, Order.PaymentType.CASH);
        order.setCreatedAt(LocalDateTime.now().minusMonths(1));
        order.setTotalAmount(new BigDecimal("200.00"));
        order.setFinalAmount(new BigDecimal("180.00"));

        Product product = product(10L, SellerProfile.OFFICIAL_SHOP_NAME, 2L);
        product.setPrice(new BigDecimal("100.00"));
        product.setUnitCost(new BigDecimal("80.00"));
        product.setSold(4);
        OrderItem orderItem = new OrderItem();
        orderItem.setProduct(product);
        orderItem.setQuantity(2);
        order.getOrderItems().add(orderItem);

        when(orderRepo.findById(99L)).thenReturn(Optional.of(order));
        when(orderRepo.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService.updateDeliveryOrderStatus(99L, OrderStatus.DELIVERED, null, null, true);
        orderService.updateDeliveryOrderStatus(99L, OrderStatus.DELIVERED, null, null, true);

        assertEquals(6, product.getSold());
        verify(productRepo, times(1)).save(product);

        ArgumentCaptor<BigDecimal> revenueCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> profitCaptor = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<String> periodCaptor = ArgumentCaptor.forClass(String.class);
        verify(revenueService, times(1)).updateRevenueFromOrder(
            revenueCaptor.capture(),
            profitCaptor.capture(),
            periodCaptor.capture()
        );
        assertEquals(new BigDecimal("180.00"), revenueCaptor.getValue());
        assertEquals(0, new BigDecimal("20.00").compareTo(profitCaptor.getValue()));
        assertEquals(LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM")),
            periodCaptor.getValue());
    }

    @Test
    void customerCanConfirmReceiptOnlyForTheirDeliveredOrder() {
        Order order = order(99L, OrderStatus.DELIVERED, Order.PaymentType.CASH);
        when(orderRepo.findById(99L)).thenReturn(Optional.of(order));
        when(orderRepo.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.confirmOrderReceived(99L);

        assertEquals(OrderStatus.COMPLETED, response.getOrderStatus());
        verify(trackingRepo).save(any(DeliveryTracking.class));
    }

    @Test
    void officialRevenueOrdersIncludeDeliveryTimeAndProfitBreakdown() {
        Order order = order(99L, OrderStatus.DELIVERED, Order.PaymentType.CASH);
        order.setTotalAmount(new BigDecimal("200.00"));
        order.setFinalAmount(new BigDecimal("180.00"));
        OrderItem item = new OrderItem();
        item.setProductName("Official headphones");
        item.setQuantity(2);
        item.setTotalPrice(new BigDecimal("180.00"));
        item.setUnitCost(new BigDecimal("70.00"));
        order.getOrderItems().add(item);

        LocalDateTime start = LocalDateTime.of(2025, 6, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2025, 7, 1, 0, 0);
        LocalDateTime deliveredAt = LocalDateTime.of(2025, 6, 12, 14, 30);
        DeliveryTracking tracking = new DeliveryTracking();
        tracking.setOrder(order);
        tracking.setTimestamp(deliveredAt);
        when(orderRepo.findRevenueOrders(
            eq(SellerProfile.OFFICIAL_SHOP_NAME),
            eq(List.of(OrderStatus.DELIVERED, OrderStatus.COMPLETED)),
            eq(OrderStatus.DELIVERED),
            eq(start),
            eq(end)
        )).thenReturn(List.of(order));
        when(trackingRepo
            .findByOrderIdInAndStatusAndTimestampGreaterThanEqualAndTimestampLessThanOrderByTimestampDesc(
                List.of(99L), OrderStatus.DELIVERED, start, end))
            .thenReturn(List.of(tracking));

        List<RevenueOrderResponse> responses = orderService.getOfficialRevenueOrders(2025, 6);

        assertEquals(1, responses.size());
        assertEquals(deliveredAt, responses.get(0).getDeliveredAt());
        assertEquals(new BigDecimal("180.00"), responses.get(0).getRevenue());
        assertEquals(new BigDecimal("140.00"), responses.get(0).getCostOfGoods());
        assertEquals(new BigDecimal("40.00"), responses.get(0).getProfit());
        assertEquals("Official headphones", responses.get(0).getItems().get(0).productName());
    }

    @Test
    void officialRevenueOrdersRejectInvalidMonth() {
        assertThrows(ResponseStatusException.class,
            () -> orderService.getOfficialRevenueOrders(2025, 13));

        verify(orderRepo, never()).findRevenueOrders(
            any(), any(), any(), any(), any());
    }

    private OrderRequest validRequest() {
        OrderRequest request = new OrderRequest();
        request.setFullName("Buyer");
        request.setPhoneNumber("0123456789");
        request.setAddress("Hanoi");
        return request;
    }

    private Product product(Long sellerId, String shopName, Long ownerId) {
        User owner = new User();
        owner.setId(ownerId);
        owner.setUsername("seller-" + ownerId);
        owner.setRoles(new HashSet<>());

        SellerProfile seller = new SellerProfile();
        seller.setId(sellerId);
        seller.setShopName(shopName);
        seller.setUser(owner);

        Product product = new Product();
        product.setId(sellerId);
        product.setName("Product " + sellerId);
        product.setSeller(seller);
        product.setActive(true);
        product.setStatus(Product.ProductStatus.APPROVED);
        product.setStock(5);
        product.setUnitCost(new BigDecimal("50.00"));
        product.setImageUrl("image.png");
        return product;
    }

    private Order order(Long id, OrderStatus status, Order.PaymentType paymentType) {
        Order order = new Order();
        order.setId(id);
        order.setStatus(status);
        order.setPaymentType(paymentType);
        order.setUser(buyer);
        SellerProfile seller = new SellerProfile();
        seller.setId(11L);
        seller.setShopName(SellerProfile.OFFICIAL_SHOP_NAME);
        order.setSeller(seller);
        order.setTotalAmount(BigDecimal.ZERO);
        order.setFinalAmount(BigDecimal.ZERO);
        return order;
    }

    private CartItem cartItem(Product product, int quantity, String unitPrice) {
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setPrice(new BigDecimal(unitPrice));
        item.setTotalPrice(new BigDecimal(unitPrice).multiply(BigDecimal.valueOf(quantity)));
        return item;
    }
}
