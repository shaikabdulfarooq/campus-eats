package com.campuseats.service;

import com.campuseats.entity.LoyaltyAccount;
import com.campuseats.repository.LoyaltyAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class LoyaltyService {

    private final LoyaltyAccountRepository loyaltyAccountRepository;

    @Transactional
    public LoyaltyAccount getOrCreateAccount(Long buyerId) {
        return loyaltyAccountRepository.findByBuyerId(buyerId)
                .orElseGet(() -> loyaltyAccountRepository.save(LoyaltyAccount.builder()
                        .buyerId(buyerId)
                        .pointsBalance(0)
                        .lifetimePoints(0)
                        .build()));
    }

    @Transactional
    public int creditPointsForOrder(Long buyerId, BigDecimal amountSpent) {
        if (buyerId == null || amountSpent == null || amountSpent.compareTo(BigDecimal.TEN) < 0) {
            return 0;
        }
        int earned = amountSpent.divide(BigDecimal.TEN, 0, RoundingMode.DOWN).intValue();
        if (earned <= 0) {
            return 0;
        }
        LoyaltyAccount account = getOrCreateAccount(buyerId);
        account.setPointsBalance(account.getPointsBalance() + earned);
        account.setLifetimePoints(account.getLifetimePoints() + earned);
        loyaltyAccountRepository.save(account);
        return earned;
    }

    @Transactional
    public BigDecimal redeemPoints(Long buyerId, int requestedPoints, BigDecimal maxDiscountAllowed) {
        if (requestedPoints <= 0 || maxDiscountAllowed == null || maxDiscountAllowed.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        LoyaltyAccount account = getOrCreateAccount(buyerId);
        int usable = Math.min(requestedPoints, account.getPointsBalance());
        int maxIntDiscount = maxDiscountAllowed.setScale(0, RoundingMode.DOWN).intValue();
        usable = Math.min(usable, maxIntDiscount);
        if (usable <= 0) {
            return BigDecimal.ZERO;
        }
        account.setPointsBalance(account.getPointsBalance() - usable);
        loyaltyAccountRepository.save(account);
        return BigDecimal.valueOf(usable);
    }
}
