package com.campuseats.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
public class RoleBasedAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        boolean buyer = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_BUYER"));
        boolean seller = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SELLER"));
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        String target;
        if (admin) {
            target = "/admin/dashboard";
        } else if (seller) {
            target = "/seller/dashboard";
        } else {
            target = "/buyer/dashboard";
        }

        log.info("Authenticated {} -> redirecting to {}", authentication.getName(), target);
        response.sendRedirect(request.getContextPath() + target);
    }
}
