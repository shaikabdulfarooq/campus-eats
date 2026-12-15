package com.campuseats.service;

import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.CheckoutResponse;
import com.campuseats.dto.OrderItemDTO;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.Address;
import com.campuseats.entity.CartItem;
import com.campuseats.entity.Order;
import com.campuseats.entity.OrderItem;
import com.campuseats.entity.Payment;
import com.campuseats.entity.Product;
import com.campuseats.entity.SellerSubOrder;
import com.campuseats.entity.User;
import com.campuseats.exception.InsufficientStockException;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.AddressRepository;
import com.campuseats.repository.CartItemRepository;
import com.campuseats.repository.CartRepository;
import com.campuseats.repository.OrderItemRepository;
import com.campuseats.repository.OrderRepository;
import com.campuseats.repository.PaymentRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.SellerSubOrderRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final AddressRepository addressRepository;
    private final OrderRepository orderRepository;
    private final SellerSubOrderRepository subOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;

    @Transactional
    public CheckoutResponse placeOrder(Long buyerId, CheckoutRequest request) {
        requireBuyer(buyerId);

        // ---------- 1. Load cart ----------
        var cartOptional = cartRepository.findByBuyerId(buyerId);
        if (cartOptional.isEmpty()) {
            throw new IllegalStateException("Your cart is empty.");
        }
        var cart = cartOptional.get();
        List<CartItem> items = cartItemRepository.findByCartIdOrderByAddedAtAsc(cart.getCartId());
        if (items.isEmpty()) {
            throw new IllegalStateException("Your cart is empty.");
        }

        // ---------- 2. Delivery address ownership ----------
        Address address = addressRepository.findByBuyerIdAndAddressId(buyerId, request.getDeliveryAddressId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Delivery address " + request.getDeliveryAddressId() + " not found for buyer " + buyerId));

        // ---------- 3. Deterministic lock order (prevents deadlocks) ----------
        List<Long> productIds = items.stream()
                .map(CartItem::getProductId)
                .distinct()
                .sorted()
                .toList();

        Map<Long, Product> lockedProducts = new LinkedHashMap<>();
        for (Long id : productIds) {
            Product product = productRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Product " + id + " no longer exists"));
            lockedProducts.put(id, product);
        }

        // ---------- 4. Validate + compute totals strictly from DB prices ----------
        BigDecimal grandTotal = BigDecimal.ZERO;
        Map<Long, List<CartItem>> itemsBySeller = new LinkedHashMap<>();

        for (CartItem item : items) {
            Product product = lockedProducts.get(item.getProductId());

            if (product.getProductStatus() != Product.ProductStatus.ACTIVE) {
                throw new InsufficientStockException(
                        product.getProductName() + " is no longer active", item.getQuantity(), 0);
            }
            Integer available = product.getAvailableQuantity() == null ? 0 : product.getAvailableQuantity();
            if (available < item.getQuantity()) {
                throw new InsufficientStockException(
                        product.getProductName(), item.getQuantity(), available);
            }

            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
            grandTotal = grandTotal.add(subtotal);

            itemsBySeller.computeIfAbsent(product.getSellerId(), k -> new java.util.ArrayList<>()).add(item);
        }

        // ---------- 5. Atomic stock decrement (locks already held) ----------
        for (CartItem item : items) {
            int decremented = productRepository.decrementStock(item.getProductId(), item.getQuantity());
            if (decremented == 0) {
                // Concurrent buyer took the last units between lock and decrement.
                throw new InsufficientStockException(
                        "Product " + item.getProductId(), item.getQuantity(), 0);
            }
        }

        // ---------- 6. Create parent Order ----------
        String orderNumber = generateOrderNumber();
        Order order = Order.builder()
                .orderNumber(orderNumber)
                .buyerId(buyerId)
                .deliveryAddressId(address.getAddressId())
                .totalAmount(grandTotal)
                .orderStatus(Order.OrderStatus.PENDING)
                .paymentStatus(Order.PaymentStatus.PENDING)
                .build();
        final Order savedOrder = orderRepository.save(order);

        // ---------- 7. Seller-scoped sub-orders + items ----------
        List<SellerSubOrderDTO> subOrderDtos = itemsBySeller.entrySet().stream()
                .map(entry -> {
                    Long sellerId = entry.getKey();
                    List<CartItem> group = entry.getValue();
                    BigDecimal subTotal = group.stream()
                            .map(item -> {
                                Product p = lockedProducts.get(item.getProductId());
                                return p.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                            })
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    SellerSubOrder sub = SellerSubOrder.builder()
                            .orderId(savedOrder.getOrderId())
                            .sellerId(sellerId)
                            .totalAmount(subTotal)
                            .subOrderStatus(SellerSubOrder.SubOrderStatus.PENDING)
                            .build();
                    SellerSubOrder savedSub = subOrderRepository.save(sub);

                    List<OrderItemDTO> itemDtos = group.stream()
                            .map(item -> {
                                Product p = lockedProducts.get(item.getProductId());
                                OrderItem orderItem = OrderItem.builder()
                                        .subOrderId(savedSub.getSubOrderId())
                                        .orderId(savedOrder.getOrderId())
                                        .productId(item.getProductId())
                                        .sellerId(sellerId)
                                        .quantity(item.getQuantity())
                                        .unitPrice(p.getPrice())
                                        .subtotal(p.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                                        .itemStatus(OrderItem.ItemStatus.PENDING)
                                        .build();
                                orderItemRepository.save(orderItem);
                                OrderItemDTO dto = new OrderItemDTO();
                                dto.setProductId(item.getProductId());
                                dto.setProductName(p.getProductName());
                                dto.setSellerId(sellerId);
                                dto.setQuantity(item.getQuantity());
                                dto.setUnitPrice(p.getPrice());
                                dto.setSubtotal(orderItem.getSubtotal());
                                dto.setItemStatus(OrderItem.ItemStatus.PENDING.name());
                                return dto;
                            })
                            .collect(Collectors.toList());

                    SellerSubOrderDTO dto = new SellerSubOrderDTO();
                    dto.setSubOrderId(savedSub.getSubOrderId());
                    dto.setSellerId(sellerId);
                    dto.setTotalAmount(subTotal);
                    dto.setSubOrderStatus(SellerSubOrder.SubOrderStatus.PENDING.name());
                    dto.setItems(itemDtos);
                    return dto;
                })
                .collect(Collectors.toList());

        // ---------- 8. Payment record ----------
        String method = request.getPaymentMethod();
        if (!"COD".equals(method) && !"ONLINE_PENDING".equals(method)) {
            throw new IllegalArgumentException("Invalid payment method: " + method);
        }
        Payment payment = Payment.builder()
                .orderId(savedOrder.getOrderId())
                .paymentMethod("COD".equals(method)
                        ? Payment.PaymentMethod.COD : Payment.PaymentMethod.ONLINE_PENDING)
                .paymentStatus(Payment.PaymentStatus.PENDING)
                .build();
        paymentRepository.save(payment);

        // ---------- 9. Clear cart only on commit ----------
        cartItemRepository.deleteAllByCartId(cart.getCartId());

        CheckoutResponse response = new CheckoutResponse();
        response.setOrderId(savedOrder.getOrderId());
        response.setOrderNumber(savedOrder.getOrderNumber());
        response.setTotalAmount(grandTotal);
        response.setOrderStatus(Order.OrderStatus.PENDING.name());
        response.setPaymentStatus(Order.OrderStatus.PENDING.name());
        response.setCreatedAt(savedOrder.getCreatedAt());
        response.setSubOrders(subOrderDtos);
        return response;
    }

    private String generateOrderNumber() {
        String ts = LocalDateTime.now().toString().replace(":", "").replace("-", "").replace("T", "");
        return "CE" + ts + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    /* ---------------------------------------------------------------- */

    private void requireBuyer(Long buyerId) {
        User user = userRepository.findById(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + buyerId + " not found"));
        if (user.getRole() != User.Role.BUYER) {
            throw new UnauthorizedAccessException("User " + buyerId + " is not a buyer.");
        }
    }
}
