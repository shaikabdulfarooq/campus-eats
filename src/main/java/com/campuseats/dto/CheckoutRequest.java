package com.campuseats.dto;

import jakarta.validation.constraints.NotNull;

public class CheckoutRequest {

    private Long deliveryAddressId;

    private Long slotId;

    private Integer redeemPoints = 0;

    @NotNull(message = "Payment method is required")
    private String paymentMethod; // "COD", "CAMPUS_WALLET", "ONLINE_PENDING"

    public Long getDeliveryAddressId() {
        return deliveryAddressId;
    }

    public void setDeliveryAddressId(Long deliveryAddressId) {
        this.deliveryAddressId = deliveryAddressId;
    }

    public Long getSlotId() {
        return slotId;
    }

    public void setSlotId(Long slotId) {
        this.slotId = slotId;
    }

    public Integer getRedeemPoints() {
        return redeemPoints;
    }

    public void setRedeemPoints(Integer redeemPoints) {
        this.redeemPoints = redeemPoints;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
