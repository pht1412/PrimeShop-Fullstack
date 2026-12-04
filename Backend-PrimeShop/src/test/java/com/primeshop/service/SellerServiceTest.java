package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.category.Category;
import com.primeshop.product.Product;
import com.primeshop.product.ProductRepo;
import com.primeshop.product.ProductResponse;
import com.primeshop.seller.SellerProfile;
import com.primeshop.seller.SellerRepo;
import com.primeshop.seller.SellerService;
import com.primeshop.seller.SellerResponse;
import com.primeshop.user.RoleRepo;
import com.primeshop.user.UserRepo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SellerServiceTest {
    @Mock
    private UserRepo userRepo;

    @Mock
    private SellerRepo sellerRepo;

    @Mock
    private ProductRepo productRepo;

    @Mock
    private RoleRepo roleRepo;

    @InjectMocks
    private SellerService sellerService;

    @Test
    void approvingPendingSellerTransitionsToVerified() {
        SellerProfile seller = new SellerProfile();
        seller.setId(12L);
        seller.setStatus(SellerProfile.SellerStatus.PENDING_REVIEW);
        when(sellerRepo.findById(12L)).thenReturn(Optional.of(seller));
        when(sellerRepo.save(seller)).thenReturn(seller);

        SellerProfile approved = sellerService.approveSeller(12L);

        assertEquals(SellerProfile.SellerStatus.VERIFIED_SELLER, approved.getStatus());
        verify(sellerRepo).save(seller);
    }

    @Test
    void cannotApproveSellerThatIsNotPending() {
        SellerProfile seller = new SellerProfile();
        seller.setStatus(SellerProfile.SellerStatus.BANNED_SELLER);
        when(sellerRepo.findById(12L)).thenReturn(Optional.of(seller));

        assertThrows(IllegalArgumentException.class, () -> sellerService.approveSeller(12L));

        verify(sellerRepo, never()).save(seller);
    }

    @Test
    void approvingPendingProductForVerifiedSellerPersistsApproval() {
        SellerProfile seller = seller(SellerProfile.SellerStatus.VERIFIED_SELLER);
        Product product = product(seller, Product.ProductStatus.PENDING);
        when(sellerRepo.findById(12L)).thenReturn(Optional.of(seller));
        when(productRepo.findById(34L)).thenReturn(Optional.of(product));
        when(productRepo.save(product)).thenReturn(product);

        ProductResponse response = sellerService.approveSellerProducts(12L, 34L);

        assertEquals(Product.ProductStatus.APPROVED.name(), product.getStatus().name());
        assertEquals("Headphones", response.getName());
        verify(productRepo).save(product);
    }

    @Test
    void rejectingPendingProductPersistsRejection() {
        SellerProfile seller = seller(SellerProfile.SellerStatus.PENDING_REVIEW);
        Product product = product(seller, Product.ProductStatus.PENDING);
        when(sellerRepo.findById(12L)).thenReturn(Optional.of(seller));
        when(productRepo.findById(34L)).thenReturn(Optional.of(product));
        when(productRepo.save(product)).thenReturn(product);

        ProductResponse response = sellerService.rejectProduct(12L, 34L);

        assertEquals(Product.ProductStatus.REJECTED, product.getStatus());
        assertEquals("Headphones", response.getName());
        verify(productRepo).save(product);
    }

    @Test
    void banningSellerUpdatesAndReturnsProfile() {
        SellerProfile seller = seller(SellerProfile.SellerStatus.VERIFIED_SELLER);
        when(sellerRepo.findById(12L)).thenReturn(Optional.of(seller));
        when(sellerRepo.save(seller)).thenReturn(seller);

        SellerResponse response = sellerService.banSeller(12L);

        assertEquals(SellerProfile.SellerStatus.BANNED_SELLER.name(), response.getStatus());
        verify(sellerRepo).save(seller);
    }

    @Test
    void sellerListMethodsMapRepositoryResultsToResponses() {
        SellerProfile seller = seller(SellerProfile.SellerStatus.PENDING_REVIEW);
        when(sellerRepo.findByStatus(SellerProfile.SellerStatus.PENDING_REVIEW)).thenReturn(List.of(seller));
        when(sellerRepo.findAll()).thenReturn(List.of(seller));
        Product product = product(seller, Product.ProductStatus.PENDING);
        when(productRepo.findByStatus(Product.ProductStatus.PENDING)).thenReturn(List.of(product));

        assertEquals(1, sellerService.getPendingSellers().size());
        assertEquals(1, sellerService.getAllSellers().size());
        assertEquals(1, sellerService.getPendingProducts().size());
    }

    private SellerProfile seller(SellerProfile.SellerStatus status) {
        SellerProfile seller = new SellerProfile();
        seller.setId(12L);
        seller.setShopName("Community Shop");
        seller.setStatus(status);
        return seller;
    }

    private Product product(SellerProfile seller, Product.ProductStatus status) {
        Category category = new Category();
        category.setName("Electronics");
        Product product = new Product();
        product.setName("Headphones");
        product.setCategory(category);
        product.setSeller(seller);
        product.setStatus(status);
        return product;
    }
}
