package com.campuseats.dto;

import com.campuseats.entity.Product;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProductDTO {

    public record AddonOption(String name, BigDecimal price, String rawToken) {}

    private Long productId;
    private Long sellerId;
    private String productName;
    private String description;
    private BigDecimal price;
    private BigDecimal effectivePrice;
    private Integer availableQuantity;
    private String category;
    private String imageUrl;
    private Product.DietaryType dietaryType;
    private Integer prepTimeMins;
    private Boolean isRapidReady;
    private BigDecimal ratingAverage;
    private Integer ratingCount;
    private Integer discountPercent;
    private Boolean isClosingSpecial;
    private String customizationOptions;
    private List<AddonOption> parsedCustomizations;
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
        dto.effectivePrice = p.getEffectivePrice();
        dto.availableQuantity = p.getAvailableQuantity();
        dto.category = p.getCategory();
        dto.imageUrl = p.getImageUrl();
        dto.dietaryType = p.getDietaryType() != null ? p.getDietaryType() : Product.DietaryType.VEG;
        dto.prepTimeMins = p.getPrepTimeMins() != null ? p.getPrepTimeMins() : 10;
        dto.isRapidReady = Boolean.TRUE.equals(p.getIsRapidReady());
        dto.ratingAverage = p.getRatingAverage() != null ? p.getRatingAverage() : BigDecimal.ZERO;
        dto.ratingCount = p.getRatingCount() != null ? p.getRatingCount() : 0;
        dto.discountPercent = p.getDiscountPercent() != null ? p.getDiscountPercent() : 0;
        dto.isClosingSpecial = Boolean.TRUE.equals(p.getIsClosingSpecial());
        dto.customizationOptions = p.getCustomizationOptions();
        dto.parsedCustomizations = parseOptions(p.getCustomizationOptions());
        dto.productStatus = p.getProductStatus();
        dto.lowStock = p.getAvailableQuantity() != null && p.getAvailableQuantity() <= 5;
        dto.createdAt = p.getCreatedAt();
        return dto;
    }

    public static List<AddonOption> parseOptions(String raw) {
        List<AddonOption> list = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return list;
        }
        for (String token : raw.split(",")) {
            String t = token.trim();
            if (t.isEmpty()) continue;
            String[] parts = t.split(":", 2);
            String name = parts[0].trim();
            BigDecimal addPrice = BigDecimal.ZERO;
            if (parts.length == 2) {
                try {
                    addPrice = new BigDecimal(parts[1].replace("+", "").trim());
                } catch (NumberFormatException ignored) {}
            }
            list.add(new AddonOption(name, addPrice, t));
        }
        return list;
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
    public BigDecimal getEffectivePrice() { return effectivePrice; }
    public void setEffectivePrice(BigDecimal effectivePrice) { this.effectivePrice = effectivePrice; }
    public Product.DietaryType getDietaryType() { return dietaryType; }
    public void setDietaryType(Product.DietaryType dietaryType) { this.dietaryType = dietaryType; }
    public Integer getPrepTimeMins() { return prepTimeMins; }
    public void setPrepTimeMins(Integer prepTimeMins) { this.prepTimeMins = prepTimeMins; }
    public Boolean getIsRapidReady() { return isRapidReady; }
    public void setIsRapidReady(Boolean isRapidReady) { this.isRapidReady = isRapidReady; }
    public BigDecimal getRatingAverage() { return ratingAverage; }
    public void setRatingAverage(BigDecimal ratingAverage) { this.ratingAverage = ratingAverage; }
    public Integer getRatingCount() { return ratingCount; }
    public void setRatingCount(Integer ratingCount) { this.ratingCount = ratingCount; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public Boolean getIsClosingSpecial() { return isClosingSpecial; }
    public void setIsClosingSpecial(Boolean isClosingSpecial) { this.isClosingSpecial = isClosingSpecial; }
    public String getCustomizationOptions() { return customizationOptions; }
    public void setCustomizationOptions(String customizationOptions) { this.customizationOptions = customizationOptions; }
    public List<AddonOption> getParsedCustomizations() { return parsedCustomizations; }
    public void setParsedCustomizations(List<AddonOption> parsedCustomizations) { this.parsedCustomizations = parsedCustomizations; }
}
