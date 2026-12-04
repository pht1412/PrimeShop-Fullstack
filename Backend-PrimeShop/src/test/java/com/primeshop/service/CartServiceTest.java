package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.cart.Cart;
import com.primeshop.cart.CartItem;
import com.primeshop.cart.CartItemRequest;
import com.primeshop.cart.CartItemRepo;
import com.primeshop.cart.CartRepo;
import com.primeshop.cart.CartService;
import com.primeshop.product.Product;
import com.primeshop.product.ProductRepo;
import com.primeshop.seller.SellerProfile;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import com.primeshop.voucher.Voucher;
import com.primeshop.voucher.VoucherRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    @Mock private CartRepo cartRepository;
    @Mock private CartItemRepo cartItemRepository;
    @Mock private ProductRepo productRepository;
    @Mock private UserRepo userRepository;
    @Mock private VoucherRepository voucherRepository;

    private CartService cartService;
    private User user;
    private Cart cart;

    @BeforeEach
    void setUp() {
        cartService = new CartService();
        ReflectionTestUtils.setField(cartService, "cartRepo", cartRepository);
        ReflectionTestUtils.setField(cartService, "cartItemRepo", cartItemRepository);
        ReflectionTestUtils.setField(cartService, "productRepo", productRepository);
        ReflectionTestUtils.setField(cartService, "userRepo", userRepository);
        ReflectionTestUtils.setField(cartService, "voucherRepository", voucherRepository);

        user = new User();
        user.setUsername("buyer");
        cart = new Cart(user);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("buyer", "password", List.of())
        );
        Mockito.lenient().when(userRepository.findByUsername("buyer")).thenReturn(Optional.of(user));
        Mockito.lenient().when(cartRepository.findByUser(user)).thenReturn(Optional.of(cart));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void cartCountReturnsTotalUnitsRatherThanDistinctProducts() {
        when(cartItemRepository.sumQuantityByCart(cart)).thenReturn(4L);

        assertEquals(4L, cartService.getCartItemCount());

        verify(cartItemRepository).sumQuantityByCart(cart);
    }

    @Test
    void addToCartPersistsNewItemForApprovedProduct() {
        Product product = product(Product.ProductStatus.APPROVED);
        when(productRepository.findBySlugAndActiveTrue("headphones")).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartAndProduct(cart, product)).thenReturn(Optional.empty());
        CartItemRequest request = request("headphones", 2);

        cartService.addToCart(request);

        org.mockito.ArgumentCaptor<CartItem> itemCaptor =
            org.mockito.ArgumentCaptor.forClass(CartItem.class);
        verify(cartItemRepository).save(itemCaptor.capture());
        assertEquals(2, itemCaptor.getValue().getQuantity());
        assertEquals(product, itemCaptor.getValue().getProduct());
    }

    @Test
    void addToCartRejectsUnapprovedProduct() {
        Product product = product(Product.ProductStatus.PENDING);
        when(productRepository.findBySlugAndActiveTrue("headphones")).thenReturn(Optional.of(product));

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> cartService.addToCart(request("headphones", 1)));

        verify(cartItemRepository, never()).save(any(CartItem.class));
    }

    @Test
    void addToCartIncrementsExistingItemAndRecalculatesTotal() {
        Product product = product(Product.ProductStatus.APPROVED);
        CartItem item = new CartItem(cart, product, 2);
        cart.getCartItems().add(item);
        when(productRepository.findBySlugAndActiveTrue("headphones")).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartAndProduct(cart, product)).thenReturn(Optional.of(item));

        var response = cartService.addToCart(request("headphones", 3));

        assertEquals(5, item.getQuantity());
        assertEquals(new BigDecimal("125.00"), response.getTotalPrice());
        verify(cartItemRepository).save(item);
        verify(cartRepository).save(cart);
    }

    @Test
    void getCartInitializesMissingItemsAndReturnsEmptyCart() {
        cart.setCartItems(null);

        var response = cartService.getCart();

        assertEquals(BigDecimal.ZERO, response.getTotalPrice());
        assertEquals(0, response.getItems().size());
    }

    @Test
    void applyVoucherToCartAttachesVoucherAndPersistsCart() {
        Voucher voucher = new Voucher();
        when(cartRepository.findById(3L)).thenReturn(Optional.of(cart));
        when(voucherRepository.findByCode("SAVE")).thenReturn(Optional.of(voucher));

        cartService.applyVoucherToCart(3L, "SAVE");

        assertEquals(List.of(voucher), cart.getVouchers());
        verify(cartRepository).save(cart);
    }

    private Product product(Product.ProductStatus status) {
        SellerProfile seller = new SellerProfile();
        seller.setShopName(SellerProfile.OFFICIAL_SHOP_NAME);
        Product product = new Product();
        product.setSlug("headphones");
        product.setStatus(status);
        product.setSeller(seller);
        product.setDiscountPrice(new BigDecimal("25.00"));
        return product;
    }

    private CartItemRequest request(String slug, int quantity) {
        CartItemRequest request = new CartItemRequest();
        request.setProductSlug(slug);
        request.setQuantity(quantity);
        return request;
    }
}
