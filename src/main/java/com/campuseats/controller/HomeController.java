package com.campuseats.controller;

import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final CurrentUserService currentUserService;

    @GetMapping("/")
    public String home(Authentication authentication) {
        return currentUserService.findUser(authentication)
                .map(user -> {
                    if (user.getRole() == User.Role.SELLER) {
                        return "redirect:/seller/dashboard";
                    }
                    if (user.getRole() == User.Role.ADMIN) {
                        return "redirect:/admin/dashboard";
                    }
                    return "redirect:/products";
                })
                .orElse("redirect:/products");
    }
}
