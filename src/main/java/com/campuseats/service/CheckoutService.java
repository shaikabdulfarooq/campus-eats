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
import com.campuseats.entity.PickupSlot;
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
import java.util.UUID;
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
    private final SlotService slotService;
    private final ComboDealService comboDealService;
    private final LoyaltyService loyaltyService;
    private final KitchenSseService kitchenSseService;

    @Transactional
    public CheckoutResponse placeOrder(Long buyerId, CheckoutRequest request) {
        User buyer = requireBuyer(buyerId);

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

        // ---------- 2. Optional delivery address ownership ----------
        Long addressId = null;
        if (request.getDeliveryAddressId() != null) {
            Address address = addressRepository.findByBuyerIdAndAddressId(buyerId, request.getDeliveryAddressId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Delivery address " + request.getDeliveryAddressId() + " not found for buyer " + buyerId));
            addressId = address.getAddressId();
        }

        // ---------- 3. Lock & book pickup slot if selected ----------
        Long bookedSlotId = null;
        if (request.getSlotId() != null) {
            PickupSlot slot = slotService.lockAndBookSlot(request.getSlotId());
            bookedSlotId = slot.getSlotId();
        }

        // ---------- 4. Deterministic lock order (prevents deadlocks) ----------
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

        // ---------- 5. Validate + compute totals strictly from DB prices ----------
        BigDecimal subtotalBeforeDiscounts = BigDecimal.ZERO;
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

            BigDecimal addonPrice = item.getAddonPrice() != null ? item.getAddonPrice() : BigDecimal.ZERO;
            BigDecimal unitPrice = product.getEffectivePrice().add(addonPrice);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
            subtotalBeforeDiscounts = subtotalBeforeDiscounts.add(subtotal);

            itemsBySeller.computeIfAbsent(product.getSellerId(), k -> new java.util.ArrayList<>()).add(item);
        }

        BigDecimal comboDiscount = comboDealService.computeComboDiscount(items, lockedProducts);
        BigDecimal afterCombo = subtotalBeforeDiscounts.subtract(comboDiscount).max(BigDecimal.ZERO);

        int requestedPoints = request.getRedeemPoints() != null ? Math.max(0, request.getRedeemPoints()) : 0;
        BigDecimal loyaltyDiscount = loyaltyService.redeemPoints(buyerId, requestedPoints, afterCombo);
        int pointsRedeemed = loyaltyDiscount.intValue();
        BigDecimal grandTotal = afterCombo.subtract(loyaltyDiscount).max(BigDecimal.ZERO);

        // ---------- 6. Atomic stock decrement (locks already held) ----------
        for (CartItem item : items) {
            int decremented = productRepository.decrementStock(item.getProductId(), item.getQuantity());
            if (decremented == 0) {
                throw new InsufficientStockException(
                        "Product " + item.getProductId(), item.getQuantity(), 0);
            }
        }

        // ---------- 7. Validate & process payment method ----------
        String method = request.getPaymentMethod();
        if (!"COD".equals(method) && !"ONLINE_PENDING".equals(method)
                && !"CAMPUS_WALLET".equals(method) && !"ONLINE_VERIFIED".equals(method)) {
            throw new IllegalArgumentException("Invalid payment method: " + method);
        }

        boolean instantPaid = "CAMPUS_WALLET".equals(method) || "ONLINE_VERIFIED".equals(method);
        if ("CAMPUS_WALLET".equals(method)) {
            BigDecimal walletBal = buyer.getCampusWalletBalance() != null
                    ? buyer.getCampusWalletBalance() : BigDecimal.ZERO;
            if (walletBal.compareTo(grandTotal) < 0) {
                throw new IllegalStateException("Insufficient Campus Wallet balance (available ₹"
                        + walletBal + ", required ₹" + grandTotal + ").");
            }
            buyer.setCampusWalletBalance(walletBal.subtract(grandTotal));
            userRepository.save(buyer);
        }

        Order.OrderStatus initialOrderStatus = instantPaid
                ? Order.OrderStatus.CONFIRMED : Order.OrderStatus.PENDING;
        Order.PaymentStatus initialPaymentStatus = instantPaid
                ? Order.PaymentStatus.PAID : Order.PaymentStatus.PENDING;
        SellerSubOrder.SubOrderStatus initialSubStatus = instantPaid
                ? SellerSubOrder.SubOrderStatus.CONFIRMED : SellerSubOrder.SubOrderStatus.PENDING;
        OrderItem.ItemStatus initialItemStatus = instantPaid
                ? OrderItem.ItemStatus.CONFIRMED : OrderItem.ItemStatus.PENDING;

        // ---------- 8. Create parent Order ----------
        String orderNumber = generateOrderNumber();
        String pickupToken = UUID.randomUUID().toString();
        String pickupOtp = String.format("%06d", ThreadLocalRandom.current().nextInt(100000, 1000000));

        Order order = Order.builder()
                .orderNumber(orderNumber)
                .buyerId(buyerId)
                .deliveryAddressId(addressId)
                .slotId(bookedSlotId)
                .pickupToken(pickupToken)
                .pickupOtp(pickupOtp)
                .loyaltyPointsRedeemed(pointsRedeemed)
                .loyaltyDiscount(loyaltyDiscount)
                .totalAmount(grandTotal)
                .orderStatus(initialOrderStatus)
                .paymentStatus(initialPaymentStatus)
                .build();
        final Order savedOrder = orderRepository.save(order);

        // ---------- 9. Seller-scoped sub-orders + items ----------
        List<SellerSubOrderDTO> subOrderDtos = itemsBySeller.entrySet().stream()
                .map(entry -> {
                    Long sellerId = entry.getKey();
                    List<CartItem> group = entry.getValue();
                    BigDecimal subTotal = group.stream()
                            .map(item -> {
                                Product p = lockedProducts.get(item.getProductId());
                                BigDecimal addon = item.getAddonPrice() != null ? item.getAddonPrice() : BigDecimal.ZERO;
                                return p.getEffectivePrice().add(addon).multiply(BigDecimal.valueOf(item.getQuantity()));
                            })
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    SellerSubOrder sub = SellerSubOrder.builder()
                            .orderId(savedOrder.getOrderId())
                            .sellerId(sellerId)
                            .totalAmount(subTotal)
                            .subOrderStatus(initialSubStatus)
                            .build();
                    SellerSubOrder savedSub = subOrderRepository.save(sub);

                    List<OrderItemDTO> itemDtos = group.stream()
                            .map(item -> {
                                Product p = lockedProducts.get(item.getProductId());
                                BigDecimal addon = item.getAddonPrice() != null ? item.getAddonPrice() : BigDecimal.ZERO;
                                BigDecimal unitPrice = p.getEffectivePrice().add(addon);
                                BigDecimal lineSubtotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
                                OrderItem orderItem = OrderItem.builder()
                                        .subOrderId(savedSub.getSubOrderId())
                                        .orderId(savedOrder.getOrderId())
                                        .productId(item.getProductId())
                                        .sellerId(sellerId)
                                        .quantity(item.getQuantity())
                                        .unitPrice(unitPrice)
                                        .subtotal(lineSubtotal)
                                        .selectedAddons(item.getSelectedAddons())
                                        .itemStatus(initialItemStatus)
                                        .build();
                                orderItemRepository.save(orderItem);
                                OrderItemDTO dto = new OrderItemDTO();
                                dto.setProductId(item.getProductId());
                                dto.setProductName(p.getProductName());
                                dto.setSellerId(sellerId);
                                dto.setQuantity(item.getQuantity());
                                dto.setUnitPrice(unitPrice);
                                dto.setSubtotal(lineSubtotal);
                                dto.setSelectedAddons(item.getSelectedAddons());
                                dto.setItemStatus(initialItemStatus.name());
                                return dto;
                            })
                            .collect(Collectors.toList());

                    SellerSubOrderDTO dto = new SellerSubOrderDTO();
                    dto.setSubOrderId(savedSub.getSubOrderId());
                    dto.setSellerId(sellerId);
                    dto.setTotalAmount(subTotal);
                    dto.setSubOrderStatus(initialSubStatus.name());
                    dto.setItems(itemDtos);
                    return dto;
                })
                .collect(Collectors.toList());

        // ---------- 10. Payment record ----------
        Payment payment = Payment.builder()
                .orderId(savedOrder.getOrderId())
                .paymentMethod(Payment.PaymentMethod.valueOf(method))
                .paymentStatus(instantPaid ? Payment.PaymentStatus.PAID : Payment.PaymentStatus.PENDING)
                .transactionRef(instantPaid ? "TXN-" + orderNumber : null)
                .build();
        paymentRepository.save(payment);

        // ---------- 11. Clear cart & push KDS SSE ----------
        cartItemRepository.deleteAllByCartId(cart.getCartId());
        for (Long sellerId : itemsBySeller.keySet()) {
            kitchenSseService.notifySellerNewOrder(sellerId, savedOrder.getOrderId());
        }

        CheckoutResponse response = new CheckoutResponse();
        response.setOrderId(savedOrder.getOrderId());
        response.setOrderNumber(savedOrder.getOrderNumber());
        response.setTotalAmount(grandTotal);
        response.setOrderStatus(initialOrderStatus.name());
        response.setPaymentStatus(initialPaymentStatus.name());
        response.setCreatedAt(savedOrder.getCreatedAt());
        response.setSubOrders(subOrderDtos);
        return response;
    }

    private String generateOrderNumber() {
        String ts = LocalDateTime.now().toString().replace(":", "").replace("-", "").replace("T", "");
        return "CE" + ts + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private User requireBuyer(Long buyerId) {
        User user = userRepository.findById(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + buyerId + " not found"));
        if (user.getRole() != User.Role.BUYER) {
            throw new UnauthorizedAccessException("User " + buyerId + " is not a buyer.");
        }
        return user;
    }
}
