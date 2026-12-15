package com.campuseats.dto;

import com.campuseats.entity.Product;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ProductDTO {

    private Long productId;
    private Long sellerId;
    private String productName;
    private String description;
    private BigDecimal price;
    private Integer availableQuantity;
    private String category;
    private String imageUrl;
    private Product.ProductStatus productStatus;
    private Boolean lowStock;
    private LocalDateTime createdAt;

    public static ProductDTO from(Product p) {
        ProductDTO dto = new ProductDTO();
        dto.productId = p.getProductId();
        dto.sellerId = p.getSellerId();
        dto.productName = p.getProductName();
        dto.description = p.getDescription();
        dto.price = p.getPrice();
        dto.availableQuantity = p.getAvailableQuantity();
        dto.category = p.getCategory();
        dto.imageUrl = p.getImageUrl();
        dto.productStatus = p.getProductStatus();
        dto.lowStock = p.getAvailableQuantity() != null && p.getAvailableQuantity() <= 5;
        dto.createdAt = p.getCreatedAt();
        return dto;
    }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Integer getAvailableQuantity() { return availableQuantity; }
    public void setAvailableQuantity(Integer availableQuantity) { this.availableQuantity = availableQuantity; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Product.ProductStatus getProductStatus() { return productStatus; }
    public void setProductStatus(Product.ProductStatus productStatus) { this.productStatus = productStatus; }
    public Boolean getLowStock() { return lowStock; }
    public void setLowStock(Boolean lowStock) { this.lowStock = lowStock; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
