package com.campuseats.dto;

import java.math.BigDecimal;

public record SellerAnalyticsDTO(
        BigDecimal totalRevenue,
        long totalOrders,
        long pendingOrders,
        long activeProducts,
        long lowStockProducts
) {
}
