package com.campuseats.dto;

import java.math.BigDecimal;
import java.util.List;

public class CartDTO {

    private Long cartId;
    private Long buyerId;
    private List<CartItemDTO> items;
    private BigDecimal subtotalBeforeDiscount;
    private BigDecimal comboDiscount;
    private BigDecimal total;
    private boolean hasStaleItems;

    public Long getCartId() { return cartId; }
    public void setCartId(Long cartId) { this.cartId = cartId; }
    public Long getBuyerId() { return buyerId; }
    public void setBuyerId(Long buyerId) { this.buyerId = buyerId; }
    public List<CartItemDTO> getItems() { return items; }
    public void setItems(List<CartItemDTO> items) { this.items = items; }
    public BigDecimal getSubtotalBeforeDiscount() { return subtotalBeforeDiscount; }
    public void setSubtotalBeforeDiscount(BigDecimal subtotalBeforeDiscount) { this.subtotalBeforeDiscount = subtotalBeforeDiscount; }
    public BigDecimal getComboDiscount() { return comboDiscount; }
    public void setComboDiscount(BigDecimal comboDiscount) { this.comboDiscount = comboDiscount; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public boolean isHasStaleItems() { return hasStaleItems; }
    public void setHasStaleItems(boolean hasStaleItems) { this.hasStaleItems = hasStaleItems; }
}
