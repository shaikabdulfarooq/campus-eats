package com.campuseats.service;

import com.campuseats.dto.OrderDTO;
import com.campuseats.dto.OrderItemDTO;
import com.campuseats.dto.SellerAnalyticsDTO;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.Order;
import com.campuseats.entity.OrderItem;
import com.campuseats.entity.Payment;
import com.campuseats.entity.PickupSlot;
import com.campuseats.entity.Product;
import com.campuseats.entity.SellerSubOrder;
import com.campuseats.entity.User;
import com.campuseats.exception.InvalidOrderTransitionException;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.OrderItemRepository;
import com.campuseats.repository.OrderRepository;
import com.campuseats.repository.PaymentRepository;
import com.campuseats.repository.PickupSlotRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.SellerSubOrderRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final SellerSubOrderRepository subOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PickupSlotRepository pickupSlotRepository;
    private final PaymentRepository paymentRepository;
    private final SlotService slotService;
    private final QrCodeService qrCodeService;
    private final LoyaltyService loyaltyService;
    private final KitchenSseService kitchenSseService;

    @Transactional(readOnly = true)
    public List<OrderDTO> getBuyerOrders(Long buyerId) {
        requireBuyer(buyerId);
        return orderRepository.findByBuyerIdOrderByCreatedAtDesc(buyerId).stream()
                .map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public OrderDTO getOrder(Long buyerId, Long orderId) {
        requireBuyer(buyerId);
        Order order = orderRepository.findByOrderIdAndBuyerId(orderId, buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));
        return toDto(order);
    }

    @Transactional
    public OrderDTO cancelOrder(Long buyerId, Long orderId) {
        requireBuyer(buyerId);
        Order order = orderRepository.findByOrderIdAndBuyerId(orderId, buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));

        if (order.getOrderStatus() != Order.OrderStatus.PENDING
                && order.getOrderStatus() != Order.OrderStatus.CONFIRMED) {
            throw new InvalidOrderTransitionException(
                    "Order " + orderId + " in status " + order.getOrderStatus()
                            + " cannot be cancelled (only PENDING or CONFIRMED).");
        }

        order.setOrderStatus(Order.OrderStatus.CANCELLED);
        order.setUpdatedAt(LocalDateTime.now());

        for (SellerSubOrder sub : order.getSubOrders()) {
            if (sub.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PENDING
                    || sub.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.CONFIRMED) {
                sub.setSubOrderStatus(SellerSubOrder.SubOrderStatus.CANCELLED);
                sub.setUpdatedAt(LocalDateTime.now());
                restoreStockForItems(sub.getItems());
                kitchenSseService.notifyStatusChanged(sub.getSellerId(), orderId, "CANCELLED");
            }
        }
        slotService.releaseSlot(order.getSlotId());
        orderRepository.save(order);
        return toDto(order);
    }

    @Transactional(readOnly = true)
    public List<SellerSubOrderDTO> getSellerSubOrders(Long sellerId) {
        requireSeller(sellerId);
        return subOrderRepository.findBySellerIdOrderByCreatedAtDesc(sellerId).stream()
                .map(this::toSubOrderDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<SellerSubOrderDTO> getSellerSubOrdersByStatus(Long sellerId,
                                                              SellerSubOrder.SubOrderStatus status) {
        requireSeller(sellerId);
        return subOrderRepository.findBySellerIdAndSubOrderStatusOrderByCreatedAtDesc(sellerId, status).stream()
                .map(this::toSubOrderDto).collect(Collectors.toList());
    }

    @Transactional
    public SellerSubOrderDTO updateSubOrderStatus(Long sellerId, Long subOrderId, String newStatus) {
        requireSeller(sellerId);
        SellerSubOrder sub = subOrderRepository.findBySubOrderIdAndSellerId(subOrderId, sellerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sub-order " + subOrderId + " not found or not owned by seller " + sellerId));

        SellerSubOrder.SubOrderStatus current = sub.getSubOrderStatus();
        SellerSubOrder.SubOrderStatus target;
        try {
            target = SellerSubOrder.SubOrderStatus.valueOf(newStatus.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidOrderTransitionException("Unknown sub-order status: " + newStatus);
        }

        validateSubOrderTransition(current, target);

        sub.setSubOrderStatus(target);
        sub.setUpdatedAt(LocalDateTime.now());
        if (target == SellerSubOrder.SubOrderStatus.COLLECTED) {
            sub.setCollectedAt(LocalDateTime.now());
        }

        OrderItem.ItemStatus mappedItemStatus = switch (target) {
            case PENDING -> OrderItem.ItemStatus.PENDING;
            case CONFIRMED -> OrderItem.ItemStatus.CONFIRMED;
            case PREPARING -> OrderItem.ItemStatus.PREPARING;
            case READY_FOR_PICKUP -> OrderItem.ItemStatus.READY_FOR_PICKUP;
            case COLLECTED -> OrderItem.ItemStatus.COLLECTED;
            case REJECTED -> OrderItem.ItemStatus.REJECTED;
            case PROCESSING -> OrderItem.ItemStatus.PROCESSING;
            case SHIPPED, OUT_FOR_DELIVERY -> OrderItem.ItemStatus.SHIPPED;
            case DELIVERED -> OrderItem.ItemStatus.DELIVERED;
            case CANCELLED -> OrderItem.ItemStatus.CANCELLED;
            case FAILED -> OrderItem.ItemStatus.FAILED;
        };
        for (OrderItem item : sub.getItems()) {
            item.setItemStatus(mappedItemStatus);
        }

        if (target == SellerSubOrder.SubOrderStatus.REJECTED
                || target == SellerSubOrder.SubOrderStatus.CANCELLED) {
            restoreStockForItems(sub.getItems());
        }

        subOrderRepository.save(sub);
        syncParentOrderStatus(sub.getOrderId(), target == SellerSubOrder.SubOrderStatus.COLLECTED);
        kitchenSseService.notifyStatusChanged(sellerId, sub.getOrderId(), target.name());
        return toSubOrderDto(sub);
    }

    @Transactional
    public SellerSubOrderDTO verifyAndCollectByTokenOrOtp(Long sellerId, String tokenOrOtp) {
        requireSeller(sellerId);
        if (tokenOrOtp == null || tokenOrOtp.isBlank()) {
            throw new IllegalArgumentException("Please enter a valid pickup OTP or QR token.");
        }
        String code = tokenOrOtp.trim();
        Order order = orderRepository.findByPickupToken(code)
                .or(() -> orderRepository.findByPickupOtp(code))
                .orElseThrow(() -> new ResourceNotFoundException("No order matches pickup code: " + code));

        SellerSubOrder sub = subOrderRepository.findByOrderIdOrderByCreatedAtAsc(order.getOrderId()).stream()
                .filter(s -> s.getSellerId().equals(sellerId))
                .findFirst()
                .orElseThrow(() -> new UnauthorizedAccessException("This order does not belong to your stall."));

        if (sub.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.COLLECTED) {
            throw new InvalidOrderTransitionException("Order is already marked COLLECTED.");
        }
        if (sub.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.CONFIRMED
                && sub.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.PREPARING
                && sub.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.READY_FOR_PICKUP) {
            throw new InvalidOrderTransitionException(
                    "Order in status " + sub.getSubOrderStatus() + " cannot be redeemed yet.");
        }

        sub.setSubOrderStatus(SellerSubOrder.SubOrderStatus.COLLECTED);
        sub.setCollectedAt(LocalDateTime.now());
        sub.setUpdatedAt(LocalDateTime.now());
        for (OrderItem item : sub.getItems()) {
            item.setItemStatus(OrderItem.ItemStatus.COLLECTED);
        }
        subOrderRepository.save(sub);

        // Mark COD payment as PAID upon counter collection
        paymentRepository.findByOrderId(order.getOrderId()).ifPresent(payment -> {
            if (payment.getPaymentStatus() == Payment.PaymentStatus.PENDING) {
                payment.setPaymentStatus(Payment.PaymentStatus.PAID);
                paymentRepository.save(payment);
                order.setPaymentStatus(Order.PaymentStatus.PAID);
            }
        });

        syncParentOrderStatus(order.getOrderId(), true);
        kitchenSseService.notifyStatusChanged(sellerId, order.getOrderId(), "COLLECTED");
        return toSubOrderDto(sub);
    }

    @Transactional(readOnly = true)
    public SellerAnalyticsDTO getSellerAnalytics(Long sellerId) {
        requireSeller(sellerId);
        List<SellerSubOrder> subs = subOrderRepository.findBySellerIdOrderByCreatedAtDesc(sellerId);

        List<SellerSubOrder> validSubs = subs.stream()
                .filter(s -> s.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.CANCELLED
                        && s.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.REJECTED
                        && s.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.FAILED)
                .toList();

        BigDecimal totalRevenue = validSubs.stream()
                .map(SellerSubOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDate today = LocalDate.now();
        BigDecimal todaysRevenue = validSubs.stream()
                .filter(s -> s.getCreatedAt() != null && s.getCreatedAt().toLocalDate().equals(today))
                .map(SellerSubOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long pendingOrders = subs.stream()
                .filter(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PENDING)
                .count();

        long activeQueue = subs.stream()
                .filter(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PENDING
                        || s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.CONFIRMED
                        || s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PREPARING
                        || s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.READY_FOR_PICKUP)
                .count();

        List<Product> products = productRepository.findBySellerIdOrderByCreatedAtDesc(sellerId);
        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getProductId, p -> p, (a, b) -> a));

        long activeProducts = products.stream()
                .filter(p -> p.getProductStatus() == Product.ProductStatus.ACTIVE)
                .count();
        long lowStockProducts = products.stream()
                .filter(p -> p.getAvailableQuantity() != null && p.getAvailableQuantity() <= ProductService.LOW_STOCK_THRESHOLD)
                .count();

        // Top selling items & waste saved via closing specials
        Map<Long, long[]> unitsMap = new HashMap<>();
        Map<Long, BigDecimal> revMap = new HashMap<>();
        BigDecimal wasteSavedAmount = BigDecimal.ZERO;

        for (SellerSubOrder sub : validSubs) {
            for (OrderItem item : sub.getItems()) {
                unitsMap.computeIfAbsent(item.getProductId(), k -> new long[1])[0] += item.getQuantity();
                revMap.merge(item.getProductId(), item.getSubtotal(), BigDecimal::add);

                Product p = productMap.get(item.getProductId());
                if (p != null && Boolean.TRUE.equals(p.getIsClosingSpecial())
                        && p.getDiscountPercent() != null && p.getDiscountPercent() > 0) {
                    BigDecimal savedPerUnit = p.getPrice().subtract(p.getEffectivePrice()).max(BigDecimal.ZERO);
                    wasteSavedAmount = wasteSavedAmount.add(savedPerUnit.multiply(BigDecimal.valueOf(item.getQuantity())));
                }
            }
        }

        List<SellerAnalyticsDTO.TopSellingItem> topSelling = unitsMap.entrySet().stream()
                .map(e -> {
                    Product p = productMap.get(e.getKey());
                    String name = p != null ? p.getProductName() : "Item #" + e.getKey();
                    return new SellerAnalyticsDTO.TopSellingItem(
                            name, e.getValue()[0], revMap.getOrDefault(e.getKey(), BigDecimal.ZERO));
                })
                .sorted(Comparator.comparingLong(SellerAnalyticsDTO.TopSellingItem::unitsSold).reversed())
                .limit(5)
                .toList();

        Map<String, Long> peakHours = new LinkedHashMap<>();
        validSubs.stream()
                .filter(s -> s.getCreatedAt() != null)
                .collect(Collectors.groupingBy(
                        s -> String.format("%02d:00", s.getCreatedAt().getHour()),
                        LinkedHashMap::new,
                        Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5)
                .forEach(e -> peakHours.put(e.getKey(), e.getValue()));

        return new SellerAnalyticsDTO(
                totalRevenue, subs.size(), pendingOrders, activeProducts, lowStockProducts,
                todaysRevenue, activeQueue, wasteSavedAmount, topSelling, peakHours);
    }

    private void syncParentOrderStatus(Long orderId, boolean checkLoyaltyCredit) {
        orderRepository.findById(orderId).ifPresent(order -> {
            List<SellerSubOrder> subs = subOrderRepository.findByOrderIdOrderByCreatedAtAsc(orderId);
            if (subs.isEmpty()) return;

            boolean allCollected = subs.stream().allMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.COLLECTED);
            boolean allDelivered = subs.stream().allMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.DELIVERED);
            boolean allCancelledOrRejected = subs.stream().allMatch(s ->
                    s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.CANCELLED
                            || s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.REJECTED);

            if (allCollected) {
                if (order.getOrderStatus() != Order.OrderStatus.COLLECTED && checkLoyaltyCredit) {
                    loyaltyService.creditPointsForOrder(order.getBuyerId(), order.getTotalAmount());
                }
                order.setOrderStatus(Order.OrderStatus.COLLECTED);
            } else if (allDelivered) {
                order.setOrderStatus(Order.OrderStatus.DELIVERED);
            } else if (allCancelledOrRejected) {
                order.setOrderStatus(Order.OrderStatus.CANCELLED);
                slotService.releaseSlot(order.getSlotId());
            } else if (subs.stream().anyMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.READY_FOR_PICKUP)) {
                order.setOrderStatus(Order.OrderStatus.READY_FOR_PICKUP);
            } else if (subs.stream().anyMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PREPARING)) {
                order.setOrderStatus(Order.OrderStatus.PREPARING);
            } else if (subs.stream().anyMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY)) {
                order.setOrderStatus(Order.OrderStatus.OUT_FOR_DELIVERY);
            } else if (subs.stream().anyMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.SHIPPED)) {
                order.setOrderStatus(Order.OrderStatus.SHIPPED);
            } else if (subs.stream().anyMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PROCESSING)) {
                order.setOrderStatus(Order.OrderStatus.PROCESSING);
            } else if (subs.stream().anyMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.CONFIRMED)) {
                order.setOrderStatus(Order.OrderStatus.CONFIRMED);
            }
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);
        });
    }

    private void validateSubOrderTransition(SellerSubOrder.SubOrderStatus from,
                                            SellerSubOrder.SubOrderStatus to) {
        if (from == to) return;

        Set<SellerSubOrder.SubOrderStatus> validFromPending = Set.of(
                SellerSubOrder.SubOrderStatus.CONFIRMED,
                SellerSubOrder.SubOrderStatus.REJECTED,
                SellerSubOrder.SubOrderStatus.CANCELLED);
        Set<SellerSubOrder.SubOrderStatus> validFromConfirmed = Set.of(
                SellerSubOrder.SubOrderStatus.PREPARING,
                SellerSubOrder.SubOrderStatus.PROCESSING,
                SellerSubOrder.SubOrderStatus.CANCELLED);
        Set<SellerSubOrder.SubOrderStatus> validFromPreparing = Set.of(
                SellerSubOrder.SubOrderStatus.READY_FOR_PICKUP,
                SellerSubOrder.SubOrderStatus.CANCELLED);
        Set<SellerSubOrder.SubOrderStatus> validFromProcessing = Set.of(
                SellerSubOrder.SubOrderStatus.SHIPPED,
                SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY,
                SellerSubOrder.SubOrderStatus.DELIVERED);

        if (from == SellerSubOrder.SubOrderStatus.PENDING && !validFromPending.contains(to)) {
            throw new InvalidOrderTransitionException("PENDING sub-order can only move to CONFIRMED, REJECTED or CANCELLED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.CONFIRMED && !validFromConfirmed.contains(to)) {
            throw new InvalidOrderTransitionException("CONFIRMED sub-order can only move to PREPARING, PROCESSING or CANCELLED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.PREPARING && !validFromPreparing.contains(to)) {
            throw new InvalidOrderTransitionException("PREPARING sub-order can only move to READY_FOR_PICKUP or CANCELLED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.READY_FOR_PICKUP && to != SellerSubOrder.SubOrderStatus.COLLECTED) {
            throw new InvalidOrderTransitionException("READY_FOR_PICKUP sub-order can only move to COLLECTED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.PROCESSING && !validFromProcessing.contains(to)) {
            throw new InvalidOrderTransitionException("PROCESSING sub-order can only move to SHIPPED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.SHIPPED && to != SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY) {
            throw new InvalidOrderTransitionException("SHIPPED sub-order can only move to OUT_FOR_DELIVERY.");
        }
        if (from == SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY && to != SellerSubOrder.SubOrderStatus.DELIVERED) {
            throw new InvalidOrderTransitionException("OUT_FOR_DELIVERY sub-order can only move to DELIVERED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.CANCELLED
                || from == SellerSubOrder.SubOrderStatus.REJECTED
                || from == SellerSubOrder.SubOrderStatus.DELIVERED
                || from == SellerSubOrder.SubOrderStatus.COLLECTED
                || from == SellerSubOrder.SubOrderStatus.FAILED) {
            throw new InvalidOrderTransitionException("Sub-order in status " + from + " is terminal and cannot change.");
        }
    }

    private void restoreStockForItems(List<OrderItem> items) {
        for (OrderItem item : items) {
            productRepository.restoreStock(item.getProductId(), item.getQuantity());
        }
    }

    private void requireBuyer(Long buyerId) {
        if (!userRepository.existsById(buyerId)
                || !userRepository.findById(buyerId).map(u -> u.getRole() == User.Role.BUYER).orElse(false)) {
            throw new UnauthorizedAccessException("User " + buyerId + " is not a buyer.");
        }
    }

    private void requireSeller(Long sellerId) {
        if (!userRepository.existsById(sellerId)
                || !userRepository.findById(sellerId).map(u -> u.getRole() == User.Role.SELLER).orElse(false)) {
            throw new UnauthorizedAccessException("User " + sellerId + " is not a seller.");
        }
    }

    private OrderDTO toDto(Order order) {
        OrderDTO dto = new OrderDTO();
        dto.setOrderId(order.getOrderId());
        dto.setOrderNumber(order.getOrderNumber());
        dto.setBuyerId(order.getBuyerId());
        dto.setDeliveryAddressId(order.getDeliveryAddressId());
        dto.setSlotId(order.getSlotId());
        if (order.getSlotId() != null) {
            pickupSlotRepository.findById(order.getSlotId())
                    .map(PickupSlot::getLabel)
                    .ifPresent(dto::setSlotLabel);
        }
        dto.setPickupToken(order.getPickupToken());
        dto.setPickupOtp(order.getPickupOtp());
        Order.OrderStatus st = order.getOrderStatus();
        if (order.getPickupToken() != null && (st == Order.OrderStatus.CONFIRMED
                || st == Order.OrderStatus.PREPARING
                || st == Order.OrderStatus.READY_FOR_PICKUP
                || st == Order.OrderStatus.PENDING)) {
            dto.setQrCodeBase64(qrCodeService.generateQrBase64(order.getPickupToken(), 220, 220));
        }
        dto.setLoyaltyPointsRedeemed(order.getLoyaltyPointsRedeemed());
        dto.setLoyaltyDiscount(order.getLoyaltyDiscount());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setOrderStatus(order.getOrderStatus().name());
        dto.setPaymentStatus(order.getPaymentStatus().name());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setSubOrders(order.getSubOrders().stream().map(this::toSubOrderDto).toList());
        dto.setCancellable(order.getOrderStatus() == Order.OrderStatus.PENDING
                || order.getOrderStatus() == Order.OrderStatus.CONFIRMED);

        // Compute estimated prep time (+10 mins if any seller has Kitchen Rush Mode enabled)
        int maxPrep = 5;
        boolean rush = false;
        for (SellerSubOrder sub : order.getSubOrders()) {
            if (userRepository.findById(sub.getSellerId())
                    .map(u -> Boolean.TRUE.equals(u.getKitchenRushMode())).orElse(false)) {
                rush = true;
            }
            for (OrderItem item : sub.getItems()) {
                int prep = productRepository.findById(item.getProductId())
                        .map(p -> p.getPrepTimeMins() != null ? p.getPrepTimeMins() : 10)
                        .orElse(10);
                maxPrep = Math.max(maxPrep, prep);
            }
        }
        dto.setEstimatedPrepMins(maxPrep + (rush ? 10 : 0));
        return dto;
    }

    private SellerSubOrderDTO toSubOrderDto(SellerSubOrder sub) {
        SellerSubOrderDTO dto = new SellerSubOrderDTO();
        dto.setSubOrderId(sub.getSubOrderId());
        dto.setSellerId(sub.getSellerId());
        dto.setSellerName(userRepository.findById(sub.getSellerId())
                .map(User::getFullName)
                .orElse("Seller #" + sub.getSellerId()));
        dto.setTotalAmount(sub.getTotalAmount());
        dto.setSubOrderStatus(sub.getSubOrderStatus().name());
        dto.setCreatedAt(sub.getCreatedAt());
        dto.setItems(sub.getItems().stream().map(this::toItemDto).toList());
        return dto;
    }

    private OrderItemDTO toItemDto(OrderItem item) {
        OrderItemDTO dto = new OrderItemDTO();
        dto.setOrderItemId(item.getOrderItemId());
        dto.setProductId(item.getProductId());
        dto.setProductName(productRepository.findById(item.getProductId())
                .map(Product::getProductName)
                .orElse("Product #" + item.getProductId()));
        dto.setSellerId(item.getSellerId());
        dto.setQuantity(item.getQuantity());
        dto.setUnitPrice(item.getUnitPrice());
        dto.setSubtotal(item.getSubtotal());
        dto.setSelectedAddons(item.getSelectedAddons());
        dto.setItemStatus(item.getItemStatus().name());
        dto.setCreatedAt(item.getCreatedAt());
        return dto;
    }
}
