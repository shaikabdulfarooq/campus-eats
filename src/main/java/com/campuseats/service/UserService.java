package com.campuseats.service;

import com.campuseats.entity.User;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.repository.UserRepository;
import com.campuseats.validation.StrongPasswordValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public User getById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " not found"));
    }

    @Transactional
    public User updateProfile(Long userId, String fullName, String phoneNumber) {
        User user = getById(userId);
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        user.setFullName(fullName.trim());
        user.setPhoneNumber(phoneNumber != null ? phoneNumber.trim() : null);
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = getById(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (!StrongPasswordValidator.isStrong(newPassword)) {
            throw new IllegalArgumentException(
                    "Password must be 8–64 characters with uppercase, lowercase, number, special character (@$!%*?&#^()_+=-), and no spaces.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Transactional
    public BigDecimal topUpWallet(Long userId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Top-up amount must be positive.");
        }
        User user = getById(userId);
        BigDecimal current = user.getCampusWalletBalance() != null ? user.getCampusWalletBalance() : BigDecimal.ZERO;
        user.setCampusWalletBalance(current.add(amount));
        userRepository.save(user);
        return user.getCampusWalletBalance();
    }

    @Transactional
    public boolean toggleKitchenRushMode(Long sellerId) {
        User seller = getById(sellerId);
        boolean next = !Boolean.TRUE.equals(seller.getKitchenRushMode());
        seller.setKitchenRushMode(next);
        userRepository.save(seller);
        return next;
    }
}
