package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.product.Product;
import com.primeshop.product.ProductRepo;
import com.primeshop.product.ProductReview;
import com.primeshop.product.ProductReviewRepo;
import com.primeshop.product.ProductReviewRequest;
import com.primeshop.review.ReviewService;
import com.primeshop.user.User;
import com.primeshop.user.UserRepo;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {
    @Mock
    private ProductReviewRepo productReviewRepo;

    @Mock
    private ProductRepo productRepo;

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private ReviewService reviewService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void addProductReviewUsesAuthenticatedUserAndRequestedProduct() {
        User user = new User();
        user.setUsername("buyer");
        user.setFullName("Buyer Name");
        Product product = new Product();
        product.setId(9L);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("buyer", "password")
        );
        when(userRepo.findByUsername("buyer")).thenReturn(Optional.of(user));
        when(productRepo.findBySlugAndActiveTrue("phone")).thenReturn(Optional.of(product));

        var response = reviewService.addProductReview(
            new ProductReviewRequest("phone", 5, "Excellent")
        );

        assertEquals("Buyer Name", response.getUsername());
        assertEquals(5, response.getRating());
        assertEquals("Excellent", response.getContent());
        ArgumentCaptor<ProductReview> reviewCaptor = ArgumentCaptor.forClass(ProductReview.class);
        verify(productReviewRepo).save(reviewCaptor.capture());
        assertSame(product, reviewCaptor.getValue().getProduct());
        assertSame(user, reviewCaptor.getValue().getUser());
    }

    @Test
    void productRatingUsesProductIdResolvedFromActiveSlug() {
        Product product = new Product();
        product.setId(9L);
        when(productRepo.findBySlugAndActiveTrue("phone")).thenReturn(Optional.of(product));
        when(productReviewRepo.findAverageRatingByProductId(9L)).thenReturn(4.5);

        assertEquals(4.5, reviewService.getProductRating("phone"));

        verify(productReviewRepo).findAverageRatingByProductId(9L);
    }
}
