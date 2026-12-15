package com.campuseats.controller;

import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
@RequiredArgsConstructor
public class GlobalModelAttributes {

    private final CurrentUserService currentUserService;

    @ModelAttribute("currentUser")
    public User currentUser(Authentication authentication) {
        return currentUserService.findUser(authentication).orElse(null);
    }

    @ModelAttribute("navDisplayName")
    public String navDisplayName(Authentication authentication) {
        return currentUserService.findUser(authentication)
                .map(u -> (u.getFullName() != null && !u.getFullName().isBlank())
                        ? u.getFullName()
                        : u.getEmail())
                .orElseGet(() -> currentUserService.resolveEmail(authentication));
    }
}
