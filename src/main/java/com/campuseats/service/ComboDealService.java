package com.campuseats.service;

import com.campuseats.entity.CartItem;
import com.campuseats.entity.ComboDeal;
import com.campuseats.entity.Product;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.ComboDealRepository;
import com.campuseats.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ComboDealService {

    private final ComboDealRepository comboDealRepository;
    private final ProductRepository productRepository;

    public record ComboDealView(
            Long comboId,
            Long sellerId,
            String title,
            String description,
            Long primaryProductId,
            String primaryProductName,
            String primaryImageUrl,
            Long secondaryProductId,
            String secondaryProductName,
            String secondaryImageUrl,
            BigDecimal originalPrice,
            BigDecimal comboPrice,
            BigDecimal savings,
            boolean isActive
    ) {}

    @Transactional(readOnly = true)
    public List<ComboDealView> listActiveCombos() {
        return comboDealRepository.findByIsActiveTrueOrderByCreatedAtDesc().stream()
                .map(this::toView)
                .filter(v -> v != null)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComboDealView> listSellerCombos(Long sellerId) {
        return comboDealRepository.findBySellerIdOrderByCreatedAtDesc(sellerId).stream()
                .map(this::toView)
                .filter(v -> v != null)
                .toList();
    }

    @Transactional
    public ComboDeal createCombo(Long sellerId, String title, String description,
                                 Long primaryProductId, Long secondaryProductId, BigDecimal comboPrice) {
        Product p1 = productRepository.findByProductIdAndSellerId(primaryProductId, sellerId)
                .orElseThrow(() -> new UnauthorizedAccessException("Primary product not owned by seller."));
        Product p2 = productRepository.findByProductIdAndSellerId(secondaryProductId, sellerId)
                .orElseThrow(() -> new UnauthorizedAccessException("Secondary product not owned by seller."));
        if (p1.getProductId().equals(p2.getProductId())) {
            throw new IllegalArgumentException("Please select two different products for a combo.");
        }
        return comboDealRepository.save(ComboDeal.builder()
                .sellerId(sellerId)
                .title(title.trim())
                .description(description != null ? description.trim() : null)
                .primaryProductId(primaryProductId)
                .secondaryProductId(secondaryProductId)
                .comboPrice(comboPrice)
                .isActive(true)
                .build());
    }

    @Transactional
    public void toggleCombo(Long sellerId, Long comboId) {
        ComboDeal deal = comboDealRepository.findById(comboId)
                .orElseThrow(() -> new ResourceNotFoundException("Combo not found"));
        if (!deal.getSellerId().equals(sellerId)) {
            throw new UnauthorizedAccessException("Combo does not belong to seller.");
        }
        deal.setIsActive(!Boolean.TRUE.equals(deal.getIsActive()));
        comboDealRepository.save(deal);
    }

    @Transactional(readOnly = true)
    public ComboDeal getCombo(Long comboId) {
        return comboDealRepository.findById(comboId)
                .orElseThrow(() -> new ResourceNotFoundException("Combo " + comboId + " not found"));
    }

    /**
     * Server-side combo discount calculation for items in cart.
     */
    @Transactional(readOnly = true)
    public BigDecimal computeComboDiscount(List<CartItem> items, Map<Long, Product> productMap) {
        if (items == null || items.isEmpty()) {
            return BigDecimal.ZERO;
        }
        Map<Long, Integer> remainingQty = new HashMap<>();
        for (CartItem item : items) {
            remainingQty.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        BigDecimal totalDiscount = BigDecimal.ZERO;
        for (ComboDeal deal : comboDealRepository.findByIsActiveTrueOrderByCreatedAtDesc()) {
            int q1 = remainingQty.getOrDefault(deal.getPrimaryProductId(), 0);
            int q2 = remainingQty.getOrDefault(deal.getSecondaryProductId(), 0);
            int pairs = Math.min(q1, q2);
            if (pairs > 0) {
                Product p1 = productMap.get(deal.getPrimaryProductId());
                Product p2 = productMap.get(deal.getSecondaryProductId());
                if (p1 != null && p2 != null) {
                    BigDecimal regularSum = p1.getEffectivePrice().add(p2.getEffectivePrice());
                    BigDecimal perPairSavings = regularSum.subtract(deal.getComboPrice());
                    if (perPairSavings.compareTo(BigDecimal.ZERO) > 0) {
                        totalDiscount = totalDiscount.add(perPairSavings.multiply(BigDecimal.valueOf(pairs)));
                        remainingQty.put(deal.getPrimaryProductId(), q1 - pairs);
                        remainingQty.put(deal.getSecondaryProductId(), q2 - pairs);
                    }
                }
            }
        }
        return totalDiscount;
    }

    private ComboDealView toView(ComboDeal deal) {
        Product p1 = productRepository.findById(deal.getPrimaryProductId()).orElse(null);
        Product p2 = productRepository.findById(deal.getSecondaryProductId()).orElse(null);
        if (p1 == null || p2 == null) {
            return null;
        }
        BigDecimal original = p1.getEffectivePrice().add(p2.getEffectivePrice());
        BigDecimal savings = original.subtract(deal.getComboPrice()).max(BigDecimal.ZERO);
        return new ComboDealView(
                deal.getComboId(),
                deal.getSellerId(),
                deal.getTitle(),
                deal.getDescription(),
                p1.getProductId(),
                p1.getProductName(),
                p1.getImageUrl(),
                p2.getProductId(),
                p2.getProductName(),
                p2.getImageUrl(),
                original,
                deal.getComboPrice(),
                savings,
                Boolean.TRUE.equals(deal.getIsActive())
        );
    }
}
