package com.campuseats.service;

import com.campuseats.dto.CartDTO;
import com.campuseats.dto.CartItemDTO;
import com.campuseats.dto.ProductDTO;
import com.campuseats.entity.Cart;
import com.campuseats.entity.CartItem;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.exception.InsufficientStockException;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.CartItemRepository;
import com.campuseats.repository.CartRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ComboDealService comboDealService;

    @Transactional
    public CartDTO addItem(Long buyerId, Long productId, Integer quantity) {
        return addItem(buyerId, productId, quantity, null);
    }

    @Transactional
    public CartDTO addItem(Long buyerId, Long productId, Integer quantity, List<String> selectedAddons) {
        requireBuyer(buyerId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product " + productId + " not found"));
        if (product.getProductStatus() != Product.ProductStatus.ACTIVE) {
            throw new InsufficientStockException(product.getProductName(), 0, 0);
        }

        // Compute server-verified addon price from product's customizationOptions
        List<ProductDTO.AddonOption> allowed = ProductDTO.parseOptions(product.getCustomizationOptions());
        List<String> validAddonNames = new ArrayList<>();
        BigDecimal addonPrice = BigDecimal.ZERO;
        if (selectedAddons != null && !selectedAddons.isEmpty() && !allowed.isEmpty()) {
            for (String chosen : selectedAddons) {
                allowed.stream()
                        .filter(opt -> opt.name().equalsIgnoreCase(chosen.trim())
                                || opt.rawToken().equalsIgnoreCase(chosen.trim()))
                        .findFirst()
                        .ifPresent(opt -> {
                            if (!validAddonNames.contains(opt.name())) {
                                validAddonNames.add(opt.name());
                            }
                        });
            }
            for (String name : validAddonNames) {
                addonPrice = addonPrice.add(allowed.stream()
                        .filter(o -> o.name().equals(name))
                        .map(ProductDTO.AddonOption::price)
                        .findFirst()
                        .orElse(BigDecimal.ZERO));
            }
        }
        String addonsStr = validAddonNames.isEmpty() ? null : String.join(", ", validAddonNames);

        Cart cart = cartRepository.findByBuyerId(buyerId)
                .map(c -> {
                    c.setUpdatedAt(LocalDateTime.now());
                    return c;
                })
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().buyerId(buyerId).build();
                    return cartRepository.save(newCart);
                });

        CartItem existing = cartItemRepository.findByCartIdAndProductId(cart.getCartId(), productId).orElse(null);
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + quantity);
            if (addonsStr != null) {
                existing.setSelectedAddons(addonsStr);
                existing.setAddonPrice(addonPrice);
            }
            cartItemRepository.save(existing);
        } else {
            CartItem item = CartItem.builder()
                    .cartId(cart.getCartId())
                    .productId(productId)
                    .quantity(quantity)
                    .selectedAddons(addonsStr)
                    .addonPrice(addonPrice)
                    .build();
            cartItemRepository.save(item);
        }
        return getValidatedCart(buyerId);
    }

    @Transactional
    public CartDTO updateItem(Long buyerId, Long cartItemId, Integer quantity) {
        requireBuyer(buyerId);
        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item " + cartItemId + " not found"));
        Cart cart = cartRepository.findById(item.getCartId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
        if (!cart.getBuyerId().equals(buyerId)) {
            throw new UnauthorizedAccessException("Cart item does not belong to buyer " + buyerId);
        }
        item.setQuantity(quantity);
        cartItemRepository.save(item);
        return getValidatedCart(buyerId);
    }

    @Transactional
    public CartDTO removeItem(Long buyerId, Long cartItemId) {
        requireBuyer(buyerId);
        CartItem item = cartItemRepository.findById(cartItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item " + cartItemId + " not found"));
        Cart cart = cartRepository.findById(item.getCartId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
        if (!cart.getBuyerId().equals(buyerId)) {
            throw new UnauthorizedAccessException("Cart item does not belong to buyer " + buyerId);
        }
        cartItemRepository.delete(item);
        return getValidatedCart(buyerId);
    }

    @Transactional(readOnly = true)
    public CartDTO getValidatedCart(Long buyerId) {
        requireBuyer(buyerId);
        Cart cart = cartRepository.findByBuyerId(buyerId).orElse(null);
        if (cart == null) {
            return new CartDTO();
        }
        List<CartItem> items = cartItemRepository.findByCartIdOrderByAddedAtAsc(cart.getCartId());
        Map<Long, Product> productMap = new HashMap<>();
        List<CartItemDTO> itemDTOs = items.stream()
                .map(item -> {
                    Product product = productRepository.findById(item.getProductId()).orElse(null);
                    if (product != null) {
                        productMap.put(product.getProductId(), product);
                    }
                    CartItemDTO dto = new CartItemDTO();
                    dto.setCartItemId(item.getCartItemId());
                    dto.setProductId(item.getProductId());
                    dto.setQuantity(item.getQuantity());
                    dto.setSelectedAddons(item.getSelectedAddons());
                    BigDecimal addonPrice = item.getAddonPrice() != null ? item.getAddonPrice() : BigDecimal.ZERO;
                    dto.setAddonPrice(addonPrice);
                    if (product != null) {
                        dto.setProductName(product.getProductName());
                        dto.setCategory(product.getCategory());
                        dto.setImageUrl(product.getImageUrl());
                        BigDecimal unitEffective = product.getEffectivePrice().add(addonPrice);
                        dto.setDbPrice(unitEffective);
                        dto.setDbAvailableQuantity(product.getAvailableQuantity());
                        dto.setDiscountPercent(product.getDiscountPercent() != null ? product.getDiscountPercent() : 0);
                        dto.setClosingSpecial(Boolean.TRUE.equals(product.getIsClosingSpecial()));
                        dto.setStockOk(product.getProductStatus() == Product.ProductStatus.ACTIVE
                                && product.getAvailableQuantity() != null
                                && product.getAvailableQuantity() >= item.getQuantity());
                        dto.setPriceChanged(false);
                    }
                    dto.setSubtotal(
                            (dto.getDbPrice() != null ? dto.getDbPrice() : BigDecimal.ZERO)
                                    .multiply(BigDecimal.valueOf(item.getQuantity())));
                    return dto;
                })
                .collect(Collectors.toList());
        BigDecimal subtotalBeforeDiscount = itemDTOs.stream()
                .map(CartItemDTO::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal comboDiscount = comboDealService.computeComboDiscount(items, productMap);
        BigDecimal finalTotal = subtotalBeforeDiscount.subtract(comboDiscount).max(BigDecimal.ZERO);

        CartDTO dto = new CartDTO();
        dto.setCartId(cart.getCartId());
        dto.setBuyerId(buyerId);
        dto.setItems(itemDTOs);
        dto.setSubtotalBeforeDiscount(subtotalBeforeDiscount);
        dto.setComboDiscount(comboDiscount);
        dto.setTotal(finalTotal);
        dto.setHasStaleItems(itemDTOs.stream().anyMatch(i -> !i.isStockOk() || i.isPriceChanged()));
        return dto;
    }

    @Transactional
    public void clearCart(Long buyerId) {
        requireBuyer(buyerId);
        cartRepository.findByBuyerId(buyerId).ifPresent(cart ->
                cartItemRepository.deleteAllByCartId(cart.getCartId()));
    }

    private void requireBuyer(Long buyerId) {
        User user = userRepository.findById(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + buyerId + " not found"));
        if (user.getRole() != User.Role.BUYER) {
            throw new UnauthorizedAccessException("User " + buyerId + " is not a buyer.");
        }
    }
}
