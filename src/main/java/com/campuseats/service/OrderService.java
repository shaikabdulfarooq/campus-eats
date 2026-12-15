package com.campuseats.service;

import com.campuseats.dto.OrderDTO;
import com.campuseats.dto.OrderItemDTO;
import com.campuseats.dto.SellerAnalyticsDTO;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.Order;
import com.campuseats.entity.OrderItem;
import com.campuseats.entity.Product;
import com.campuseats.entity.SellerSubOrder;
import com.campuseats.entity.User;
import com.campuseats.exception.InvalidOrderTransitionException;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.OrderItemRepository;
import com.campuseats.repository.OrderRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.SellerSubOrderRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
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

        // Restore stock for every sub-order item being cancelled.
        for (SellerSubOrder sub : order.getSubOrders()) {
            if (sub.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PENDING
                    || sub.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.CONFIRMED) {
                sub.setSubOrderStatus(SellerSubOrder.SubOrderStatus.CANCELLED);
                sub.setUpdatedAt(LocalDateTime.now());
                restoreStockForItems(sub.getItems());
            }
        }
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

        OrderItem.ItemStatus mappedItemStatus = switch (target) {
            case PENDING -> OrderItem.ItemStatus.PENDING;
            case CONFIRMED -> OrderItem.ItemStatus.CONFIRMED;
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

        // Rejecting or cancelling a sub-order restores stock.
        if (target == SellerSubOrder.SubOrderStatus.REJECTED
                || target == SellerSubOrder.SubOrderStatus.CANCELLED) {
            restoreStockForItems(sub.getItems());
        }

        subOrderRepository.save(sub);
        syncParentOrderStatus(sub.getOrderId());
        return toSubOrderDto(sub);
    }

    @Transactional(readOnly = true)
    public SellerAnalyticsDTO getSellerAnalytics(Long sellerId) {
        requireSeller(sellerId);
        List<SellerSubOrder> subs = subOrderRepository.findBySellerIdOrderByCreatedAtDesc(sellerId);
        BigDecimal totalRevenue = subs.stream()
                .filter(s -> s.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.CANCELLED
                        && s.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.REJECTED
                        && s.getSubOrderStatus() != SellerSubOrder.SubOrderStatus.FAILED)
                .map(SellerSubOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long pendingOrders = subs.stream()
                .filter(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.PENDING)
                .count();
        List<Product> products = productRepository.findBySellerIdOrderByCreatedAtDesc(sellerId);
        long activeProducts = products.stream()
                .filter(p -> p.getProductStatus() == Product.ProductStatus.ACTIVE)
                .count();
        long lowStockProducts = products.stream()
                .filter(p -> p.getAvailableQuantity() != null && p.getAvailableQuantity() <= ProductService.LOW_STOCK_THRESHOLD)
                .count();
        return new SellerAnalyticsDTO(totalRevenue, subs.size(), pendingOrders, activeProducts, lowStockProducts);
    }

    private void syncParentOrderStatus(Long orderId) {
        orderRepository.findById(orderId).ifPresent(order -> {
            List<SellerSubOrder> subs = subOrderRepository.findByOrderIdOrderByCreatedAtAsc(orderId);
            if (subs.isEmpty()) return;
            boolean allDelivered = subs.stream().allMatch(s -> s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.DELIVERED);
            boolean allCancelledOrRejected = subs.stream().allMatch(s ->
                    s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.CANCELLED
                            || s.getSubOrderStatus() == SellerSubOrder.SubOrderStatus.REJECTED);
            if (allDelivered) {
                order.setOrderStatus(Order.OrderStatus.DELIVERED);
            } else if (allCancelledOrRejected) {
                order.setOrderStatus(Order.OrderStatus.CANCELLED);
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

    /* ---------------------------------------------------------------- */

    private void validateSubOrderTransition(SellerSubOrder.SubOrderStatus from,
                                            SellerSubOrder.SubOrderStatus to) {
        if (from == to) return;
        Set<SellerSubOrder.SubOrderStatus> validFromPending =
                Set.of(SellerSubOrder.SubOrderStatus.CONFIRMED,
                        SellerSubOrder.SubOrderStatus.REJECTED,
                        SellerSubOrder.SubOrderStatus.CANCELLED);
        Set<SellerSubOrder.SubOrderStatus> validFromConfirmed =
                Set.of(SellerSubOrder.SubOrderStatus.PROCESSING,
                        SellerSubOrder.SubOrderStatus.CANCELLED);
        Set<SellerSubOrder.SubOrderStatus> chain =
                Set.of(SellerSubOrder.SubOrderStatus.SHIPPED,
                        SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY,
                        SellerSubOrder.SubOrderStatus.DELIVERED);

        if (from == SellerSubOrder.SubOrderStatus.PENDING && !validFromPending.contains(to)) {
            throw new InvalidOrderTransitionException("PENDING sub-order can only move to CONFIRMED, REJECTED or CANCELLED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.CONFIRMED && !validFromConfirmed.contains(to)) {
            throw new InvalidOrderTransitionException("CONFIRMED sub-order can only move to PROCESSING or CANCELLED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.PROCESSING && !chain.contains(to)) {
            throw new InvalidOrderTransitionException("PROCESSING sub-order can only move to SHIPPED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.SHIPPED
                && to != SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY) {
            throw new InvalidOrderTransitionException("SHIPPED sub-order can only move to OUT_FOR_DELIVERY.");
        }
        if (from == SellerSubOrder.SubOrderStatus.OUT_FOR_DELIVERY
                && to != SellerSubOrder.SubOrderStatus.DELIVERED) {
            throw new InvalidOrderTransitionException("OUT_FOR_DELIVERY sub-order can only move to DELIVERED.");
        }
        if (from == SellerSubOrder.SubOrderStatus.CANCELLED || from == SellerSubOrder.SubOrderStatus.REJECTED
                || from == SellerSubOrder.SubOrderStatus.DELIVERED || from == SellerSubOrder.SubOrderStatus.FAILED) {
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
                || userRepository.findById(buyerId).map(u -> u.getRole() == User.Role.BUYER).orElse(false) == false) {
            throw new UnauthorizedAccessException("User " + buyerId + " is not a buyer.");
        }
    }

    private void requireSeller(Long sellerId) {
        if (!userRepository.existsById(sellerId)
                || userRepository.findById(sellerId).map(u -> u.getRole() == User.Role.SELLER).orElse(false) == false) {
            throw new UnauthorizedAccessException("User " + sellerId + " is not a seller.");
        }
    }

    /* ---------------------------------------------------------------- */

    private OrderDTO toDto(Order order) {
        OrderDTO dto = new OrderDTO();
        dto.setOrderId(order.getOrderId());
        dto.setOrderNumber(order.getOrderNumber());
        dto.setBuyerId(order.getBuyerId());
        dto.setDeliveryAddressId(order.getDeliveryAddressId());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setOrderStatus(order.getOrderStatus().name());
        dto.setPaymentStatus(order.getPaymentStatus().name());
        dto.setCreatedAt(order.getCreatedAt());
        dto.setSubOrders(order.getSubOrders().stream().map(this::toSubOrderDto).toList());
        dto.setCancellable(order.getOrderStatus() == Order.OrderStatus.PENDING
                || order.getOrderStatus() == Order.OrderStatus.CONFIRMED);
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
        dto.setItemStatus(item.getItemStatus().name());
        dto.setCreatedAt(item.getCreatedAt());
        return dto;
    }
}
