package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.category.Category;
import com.primeshop.category.CategoryRepo;
import com.primeshop.product.Product;
import com.primeshop.product.ProductImage;
import com.primeshop.product.ProductImageRepo;
import com.primeshop.product.ProductRepo;
import com.primeshop.product.ProductRequest;
import com.primeshop.product.ProductResponse;
import com.primeshop.product.ProductSpecRepo;
import com.primeshop.product.ProductService;
import com.primeshop.seller.SellerProfile;
import com.primeshop.seller.SellerRepo;
import com.primeshop.user.User;
import com.primeshop.utils.SecurityUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    private ProductRepo productRepo;

    @Mock
    private CategoryRepo categoryRepo;

    @Mock
    private SellerRepo sellerRepo;

    @Mock
    private ProductSpecRepo productSpecRepo;

    @Mock
    private ProductImageRepo productImageRepo;

    @Mock
    private com.primeshop.product.ProductReviewRepo productReviewRepo;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private ProductService productService;

    @Test
    void activeCatalogOnlyIncludesApprovedOfficialProducts() {
        Product officialApproved = product("PrimeShop Official", Product.ProductStatus.APPROVED);
        Product c2cApproved = product("Community Seller", Product.ProductStatus.APPROVED);
        Product officialPending = product("PrimeShop Official", Product.ProductStatus.PENDING);
        when(productRepo.findByActiveTrue())
            .thenReturn(List.of(officialApproved, c2cApproved, officialPending));

        List<ProductResponse> results = productService.getActiveProducts();

        assertEquals(1, results.size());
        assertEquals("PrimeShop Official", results.get(0).getShopName());
    }

    @Test
    void adminProductRequiresPositiveCostBeforePersisting() {
        var request = new ProductRequest();
        request.setUnitCost(java.math.BigDecimal.ZERO);

        assertThrows(IllegalArgumentException.class, () -> productService.addAdminProduct(request, 9L));

        verify(categoryRepo, never()).findById(1L);
        verify(sellerRepo, never()).findById(9L);
        verify(productRepo, never()).save(org.mockito.ArgumentMatchers.any(Product.class));
    }

    @Test
    void addProductCreatesPendingListingWithNormalizedUniqueSlugAndImages() {
        Category category = new Category();
        category.setName("Electronics");
        SellerProfile seller = seller(9L, "Community Shop");
        when(categoryRepo.findById(2L)).thenReturn(Optional.of(category));
        when(sellerRepo.findById(9L)).thenReturn(Optional.of(seller));
        when(productRepo.existsBySlug("wireless-headphones")).thenReturn(true);
        when(productRepo.existsBySlug("wireless-headphones-1")).thenReturn(false);
        Product[] savedProduct = new Product[1];
        when(productRepo.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            saved.setId(21L);
            savedProduct[0] = saved;
            return saved;
        });
        when(productRepo.findById(21L)).thenAnswer(invocation -> Optional.of(savedProduct[0]));
        ProductRequest request = request();
        request.setImages(List.of(" front.png ", "front.png", "", "back.png"));

        ProductResponse response = productService.addProduct(request, 9L);

        assertEquals("wireless-headphones-1", response.getSlug());
        assertEquals("front.png", response.getImageUrl());
        assertEquals("Community Shop", response.getShopName());
        verify(productRepo).save(any(Product.class));
        Product saved = savedProduct[0];
        assertEquals(Product.ProductStatus.PENDING, saved.getStatus());
        assertNull(saved.getUnitCost());
        assertEquals(List.of("front.png", "back.png"),
            saved.getImages().stream().map(ProductImage::getUrl).toList());
        verify(productImageRepo).saveAll(anyList());
    }

    @Test
    void addAdminProductPersistsApprovedListingWithCost() {
        Category category = new Category();
        category.setName("Electronics");
        SellerProfile seller = seller(9L, SellerProfile.OFFICIAL_SHOP_NAME);
        when(categoryRepo.findById(2L)).thenReturn(Optional.of(category));
        when(sellerRepo.findById(9L)).thenReturn(Optional.of(seller));
        when(productRepo.existsBySlug("wireless-headphones")).thenReturn(false);
        Product[] savedProduct = new Product[1];
        when(productRepo.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            saved.setId(22L);
            savedProduct[0] = saved;
            return saved;
        });
        when(productRepo.findById(22L)).thenAnswer(invocation -> Optional.of(savedProduct[0]));
        ProductRequest request = request();
        request.setUnitCost(new BigDecimal("125.00"));

        ProductResponse response = productService.addAdminProduct(request, 9L);

        assertEquals("wireless-headphones", response.getSlug());
        verify(productRepo).save(any(Product.class));
        assertEquals(Product.ProductStatus.APPROVED, savedProduct[0].getStatus());
        assertEquals(new BigDecimal("125.00"), savedProduct[0].getUnitCost());
    }

    @Test
    void adminUpdateCanApprovePendingOfficialProductAndRecalculateDiscountPrice() {
        Product product = product(SellerProfile.OFFICIAL_SHOP_NAME, Product.ProductStatus.PENDING);
        product.setId(5L);
        product.setPrice(new BigDecimal("100.00"));
        product.setDiscountPercent(new BigDecimal("10.00"));
        product.setDiscountPrice(new BigDecimal("90.00"));
        when(productRepo.findById(5L)).thenReturn(Optional.of(product));
        when(productRepo.save(product)).thenReturn(product);
        ProductRequest request = new ProductRequest();
        request.setName("Updated Phone");
        request.setPrice(new BigDecimal("200.00"));

        ProductResponse response = productService.updateAdminProduct(5L, request);

        assertEquals("Updated Phone", response.getName());
        assertEquals(Product.ProductStatus.APPROVED.name(), product.getStatus().name());
        assertEquals(BigDecimal.ZERO, product.getDiscountPercent());
        assertEquals(new BigDecimal("200.00"), product.getDiscountPrice());
        verify(productRepo).save(product);
    }

    @Test
    void sellerUpdateRequiresOwnershipAndSubmitsProductForReview() {
        User user = new User();
        user.setId(3L);
        SellerProfile seller = seller(9L, "Community Shop");
        seller.getUser().setId(3L);
        Product product = product("Community Shop", Product.ProductStatus.APPROVED);
        product.setId(5L);
        product.setSeller(seller);
        when(securityUtils.getCurrentUser()).thenReturn(user);
        when(sellerRepo.findByUserId(3L)).thenReturn(Optional.of(seller));
        when(productRepo.findById(5L)).thenReturn(Optional.of(product));
        when(productRepo.save(product)).thenReturn(product);
        ProductRequest request = new ProductRequest();
        request.setName("Seller edit");

        ProductResponse response = productService.updateProduct(5L, request);

        assertEquals("Seller edit", response.getName());
        assertEquals(Product.ProductStatus.PENDING, product.getStatus());
        verify(productRepo).save(product);

        SellerProfile otherSeller = seller(10L, "Other Shop");
        Product otherProduct = product("Other Shop", Product.ProductStatus.APPROVED);
        otherProduct.setId(6L);
        otherProduct.setSeller(otherSeller);
        when(productRepo.findById(6L)).thenReturn(Optional.of(otherProduct));
        assertThrows(RuntimeException.class, () -> productService.updateProduct(6L, request));
    }

    @Test
    void productReadAndImageOperationsRespectActiveOfficialListing() {
        Product official = product(SellerProfile.OFFICIAL_SHOP_NAME, Product.ProductStatus.APPROVED);
        official.setId(5L);
        official.setSlug("phone");
        ProductImage image = new ProductImage();
        image.setUrl("front.png");
        image.setProduct(official);
        official.getImages().add(image);
        when(productRepo.findBySlugAndActiveTrue("phone")).thenReturn(Optional.of(official));
        when(productRepo.findBySlugAndActiveTrue("c2c-phone"))
            .thenReturn(Optional.of(product("Community Shop", Product.ProductStatus.APPROVED)));
        when(productImageRepo.save(any(ProductImage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productRepo.save(official)).thenReturn(official);

        assertEquals("phone", productService.getProductBySlug("phone").getSlug());
        assertThrows(RuntimeException.class, () -> productService.getProductBySlug("c2c-phone"));
        assertEquals(List.of("front.png"), productService.getProductImages("phone"));
        productService.addImagesToProduct("phone", List.of("back.png"));
        productService.deleteProductImage("phone", "front.png");
        assertEquals(List.of("back.png"), productService.getProductImages("phone"));
        verify(productImageRepo).delete(image);
    }

    @Test
    void rateProductUpdatesRatingAndProductRepository() {
        Product product = product(SellerProfile.OFFICIAL_SHOP_NAME, Product.ProductStatus.APPROVED);
        product.setSlug("phone");
        product.setRating(4.0);
        product.setRatingCount(1);
        when(productRepo.findBySlugAndActiveTrue("phone")).thenReturn(Optional.of(product));
        when(productRepo.save(product)).thenReturn(product);

        ProductResponse response = productService.rateProduct("phone", 2.0);

        assertEquals(3.0, response.getRating());
        verify(productRepo).save(product);
    }

    private ProductRequest request() {
        ProductRequest request = new ProductRequest();
        request.setName("Wireless Headphones");
        request.setBrand("Prime");
        request.setPrice(new BigDecimal("250.00"));
        request.setDiscountPercent(BigDecimal.ZERO);
        request.setCategoryId(2L);
        request.setStock(5);
        request.setDescription("Headphones");
        return request;
    }

    private SellerProfile seller(Long id, String shopName) {
        SellerProfile seller = new SellerProfile();
        seller.setId(id);
        seller.setShopName(shopName);
        seller.setStatus(SellerProfile.SellerStatus.VERIFIED_SELLER);
        User owner = new User();
        owner.setId(id);
        owner.setUsername("seller-" + id);
        seller.setUser(owner);
        return seller;
    }

    private Product product(String shopName, Product.ProductStatus status) {
        Category category = new Category();
        category.setName("Electronics");

        SellerProfile seller = seller(9L, shopName);

        Product product = new Product();
        product.setName("Phone");
        product.setCategory(category);
        product.setSeller(seller);
        product.setStatus(status);
        product.setActive(true);
        return product;
    }
}
