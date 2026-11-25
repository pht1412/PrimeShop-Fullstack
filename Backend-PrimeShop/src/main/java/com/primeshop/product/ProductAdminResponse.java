package com.primeshop.product;

import java.util.List;
import java.util.stream.Collectors;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ProductAdminResponse extends ProductCardResponse {
    private Integer stock;
    private BigDecimal unitCost;
    private List<String> images;
    private List<ProductSpecResponse> specs;
    private String description;

    public ProductAdminResponse(Product product) {
        super(product);
        this.stock = product.getStock();
        this.unitCost = product.getUnitCost();
        this.images = product.getImages().stream()
            .map(ProductImage::getUrl)
            .collect(Collectors.toList());
        this.specs = product.getSpecs().stream()
            .map(ProductSpecResponse::new)
            .collect(Collectors.toList());
        String description = product.getDescription();
        this.description = description == null || "undefined".equalsIgnoreCase(description.trim())
            ? ""
            : description;
    }
}
