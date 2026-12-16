package com.campuseats.dto;

import com.campuseats.entity.Product;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public class ProductRequest {

    @NotBlank
    @Size(max = 200)
    private String productName;

    @Size(max = 2000)
    private String description;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = true)
    @Digits(integer = 10, fraction = 2)
    private BigDecimal price;

    @NotNull
    @Min(0)
    private Integer availableQuantity;

    @Size(max = 100)
    private String category;

    @Size(max = 500)
    private String imageUrl;

    private Product.ProductStatus productStatus;

    private Product.DietaryType dietaryType = Product.DietaryType.VEG;

    @Min(1)
    @Max(120)
    private Integer prepTimeMins = 10;

    private Boolean isRapidReady = Boolean.FALSE;

    @Min(0)
    @Max(90)
    private Integer discountPercent = 0;

    private Boolean isClosingSpecial = Boolean.FALSE;

    @Size(max = 1000)
    private String customizationOptions;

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
    public Product.DietaryType getDietaryType() { return dietaryType; }
    public void setDietaryType(Product.DietaryType dietaryType) { this.dietaryType = dietaryType; }
    public Integer getPrepTimeMins() { return prepTimeMins; }
    public void setPrepTimeMins(Integer prepTimeMins) { this.prepTimeMins = prepTimeMins; }
    public Boolean getIsRapidReady() { return isRapidReady; }
    public void setIsRapidReady(Boolean isRapidReady) { this.isRapidReady = isRapidReady; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
    public Boolean getIsClosingSpecial() { return isClosingSpecial; }
    public void setIsClosingSpecial(Boolean isClosingSpecial) { this.isClosingSpecial = isClosingSpecial; }
    public String getCustomizationOptions() { return customizationOptions; }
    public void setCustomizationOptions(String customizationOptions) { this.customizationOptions = customizationOptions; }
}
