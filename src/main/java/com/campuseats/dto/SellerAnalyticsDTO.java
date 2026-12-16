package com.campuseats.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record SellerAnalyticsDTO(
        BigDecimal totalRevenue,
        long totalOrders,
        long pendingOrders,
        long activeProducts,
        long lowStockProducts,
        BigDecimal todaysRevenue,
        long activeQueue,
        BigDecimal wasteSavedAmount,
        List<TopSellingItem> topSellingItems,
        Map<String, Long> peakHourBreakdown
) {
    public record TopSellingItem(String productName, long unitsSold, BigDecimal revenue) {}

    public SellerAnalyticsDTO(
            BigDecimal totalRevenue,
            long totalOrders,
            long pendingOrders,
            long activeProducts,
            long lowStockProducts) {
        this(totalRevenue, totalOrders, pendingOrders, activeProducts, lowStockProducts,
                BigDecimal.ZERO, 0L, BigDecimal.ZERO, List.of(), Map.of());
    }
}
