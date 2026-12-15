package com.campuseats.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class SellerSubOrderDTO {

    private Long subOrderId;
    private Long sellerId;
    private String sellerName;
    private BigDecimal totalAmount;
    private String subOrderStatus;
    private LocalDateTime createdAt;
    private List<OrderItemDTO> items;

    public Long getSubOrderId() { return subOrderId; }
    public void setSubOrderId(Long subOrderId) { this.subOrderId = subOrderId; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public String getSellerName() { return sellerName; }
    public void setSellerName(String sellerName) { this.sellerName = sellerName; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getSubOrderStatus() { return subOrderStatus; }
    public void setSubOrderStatus(String subOrderStatus) { this.subOrderStatus = subOrderStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public List<OrderItemDTO> getItems() { return items; }
    public void setItems(List<OrderItemDTO> items) { this.items = items; }
}
