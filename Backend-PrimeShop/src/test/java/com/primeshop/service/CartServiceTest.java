package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.cart.Cart;
import com.primeshop.cart.CartItemRepo;
import com.primeshop.cart.CartRepo;
import com.primeshop.cart.CartService;
import com.primeshop.product.ProductRepo;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import com.primeshop.voucher.VoucherRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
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
        when(userRepository.findByUsername("buyer")).thenReturn(Optional.of(user));
        when(cartRepository.findByUser(user)).thenReturn(Optional.of(cart));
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
}
