package com.campuseats.security;

import com.campuseats.entity.Cart;
import com.campuseats.entity.User;
import com.campuseats.repository.CartRepository;
import com.campuseats.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthUserProvisioningService {

    public static final String SESSION_PORTAL_ROLE_KEY = "OAUTH2_PORTAL_ROLE";

    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final PasswordEncoder randomPasswordEncoder = new BCryptPasswordEncoder();

    @Transactional
    public User provisionOrLinkGoogleUser(String email, String fullName, String providerId) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Google account did not provide an email address.");
        }
        String normalizedEmail = email.trim().toLowerCase();
        User.Role requestedRole = resolveRequestedRoleFromSession();

        return userRepository.findByEmail(normalizedEmail)
                .map(existing -> {
                    boolean changed = false;
                    if (existing.getAuthProvider() != User.AuthProvider.GOOGLE) {
                        existing.setAuthProvider(User.AuthProvider.GOOGLE);
                        changed = true;
                    }
                    if (providerId != null && !providerId.isBlank()
                            && !providerId.equals(existing.getProviderId())) {
                        existing.setProviderId(providerId);
                        changed = true;
                    }
                    if ((existing.getFullName() == null || existing.getFullName().isBlank())
                            && fullName != null && !fullName.isBlank()) {
                        existing.setFullName(fullName.trim());
                        changed = true;
                    }
                    User saved = changed ? userRepository.save(existing) : existing;
                    log.info("Google Sign-In linked existing user {} with role {}", saved.getEmail(), saved.getRole());
                    return saved;
                })
                .orElseGet(() -> {
                    String displayName = (fullName != null && !fullName.isBlank())
                            ? fullName.trim()
                            : normalizedEmail.substring(0, normalizedEmail.indexOf('@'));
                    User newUser = User.builder()
                            .fullName(displayName)
                            .email(normalizedEmail)
                            .passwordHash(randomPasswordEncoder.encode(UUID.randomUUID().toString()))
                            .role(requestedRole)
                            .accountStatus(User.AccountStatus.ACTIVE)
                            .authProvider(User.AuthProvider.GOOGLE)
                            .providerId(providerId)
                            .build();
                    User saved = userRepository.save(newUser);
                    if (saved.getRole() == User.Role.BUYER && cartRepository.findByBuyerId(saved.getUserId()).isEmpty()) {
                        cartRepository.save(Cart.builder().buyerId(saved.getUserId()).build());
                    }
                    log.info("Auto-provisioned new Google user {} with role {}", saved.getEmail(), saved.getRole());
                    return saved;
                });
    }

    private User.Role resolveRequestedRoleFromSession() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            HttpSession session = request.getSession(false);
            if (session != null) {
                Object roleAttr = session.getAttribute(SESSION_PORTAL_ROLE_KEY);
                session.removeAttribute(SESSION_PORTAL_ROLE_KEY);
                if (roleAttr instanceof User.Role role && (role == User.Role.BUYER || role == User.Role.SELLER)) {
                    return role;
                }
                if (roleAttr instanceof String str) {
                    if ("SELLER".equalsIgnoreCase(str)) {
                        return User.Role.SELLER;
                    }
                }
            }
        }
        return User.Role.BUYER;
    }
}
