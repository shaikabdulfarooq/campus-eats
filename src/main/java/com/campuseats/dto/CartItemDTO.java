package com.campuseats.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CartItemDTO {

    private Long cartItemId;
    private Long productId;
    private String productName;
    private Integer quantity;
    private BigDecimal cartPrice;          // price at time of adding to cart
    private BigDecimal dbPrice;            // live price in DB now
    private Integer dbAvailableQuantity;   // live stock in DB now
    private BigDecimal subtotal;           // quantity * dbPrice
    private boolean stockOk;               // dbAvailableQuantity >= quantity
    private boolean priceChanged;          // dbPrice != cartPrice
    private String category;
    private String imageUrl;
    private LocalDateTime addedAt;

    public Long getCartItemId() { return cartItemId; }
    public void setCartItemId(Long cartItemId) { this.cartItemId = cartItemId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getCartPrice() { return cartPrice; }
    public void setCartPrice(BigDecimal cartPrice) { this.cartPrice = cartPrice; }
    public BigDecimal getDbPrice() { return dbPrice; }
    public void setDbPrice(BigDecimal dbPrice) { this.dbPrice = dbPrice; }
    public Integer getDbAvailableQuantity() { return dbAvailableQuantity; }
    public void setDbAvailableQuantity(Integer dbAvailableQuantity) { this.dbAvailableQuantity = dbAvailableQuantity; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public boolean isStockOk() { return stockOk; }
    public void setStockOk(boolean stockOk) { this.stockOk = stockOk; }
    public boolean isPriceChanged() { return priceChanged; }
    public void setPriceChanged(boolean priceChanged) { this.priceChanged = priceChanged; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public LocalDateTime getAddedAt() { return addedAt; }
    public void setAddedAt(LocalDateTime addedAt) { this.addedAt = addedAt; }
}
