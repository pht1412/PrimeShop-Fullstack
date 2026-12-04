package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.seller.SellerRepo;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import com.primeshop.user.UserService;
import com.primeshop.user.UserUpdateRequest;
import java.util.Optional;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    private UserRepo userRepo;

    @Mock
    private SellerRepo sellerRepo;

    @InjectMocks
    private UserService userService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updateUserPreservesExistingAvatarWhenRequestOmitsIt() {
        User user = new User();
        user.setUsername("buyer");
        user.setAvatar("existing.png");
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("buyer", "password", List.of())
        );
        when(userRepo.findByUsername("buyer")).thenReturn(Optional.of(user));
        when(userRepo.save(user)).thenReturn(user);

        UserUpdateRequest request = new UserUpdateRequest();
        request.setFullName("Buyer Name");
        request.setPhoneNumber("0123456789");
        request.setAddress("Hanoi");

        User updated = userService.updateUser(request);

        assertEquals("Buyer Name", updated.getFullName());
        assertEquals("0123456789", updated.getPhoneNumber());
        assertEquals("Hanoi", updated.getAddress());
        assertEquals("existing.png", updated.getAvatar());
        verify(userRepo).save(user);
    }
}
