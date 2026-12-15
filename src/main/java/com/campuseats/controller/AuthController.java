package com.campuseats.controller;

import com.campuseats.dto.LoginRequest;
import com.campuseats.dto.SignupRequest;
import com.campuseats.entity.User;
import com.campuseats.repository.UserRepository;
import com.campuseats.security.OAuthUserProvisioningService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${spring.security.oauth2.client.registration.google.client-id:disabled}")
    private String googleClientId;

    @GetMapping("/google")
    public String googleLogin(@RequestParam(defaultValue = "BUYER") String role,
                              HttpServletRequest request,
                              RedirectAttributes redirectAttributes) {
        User.Role portalRole = "SELLER".equalsIgnoreCase(role) ? User.Role.SELLER : User.Role.BUYER;
        if (googleClientId == null || googleClientId.isBlank()
                || "disabled".equalsIgnoreCase(googleClientId.trim())) {
            redirectAttributes.addFlashAttribute("error",
                    "Google Sign-In is not configured yet. Please set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET or sign in with email and password.");
            return "redirect:/auth/login?role=" + portalRole.name().toLowerCase();
        }
        request.getSession(true).setAttribute(OAuthUserProvisioningService.SESSION_PORTAL_ROLE_KEY, portalRole);
        return "redirect:/oauth2/authorization/google";
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String role,
                        @RequestParam(required = false) String error,
                        @RequestParam(required = false) String logout,
                        Model model) {
        model.addAttribute("role", role != null ? role : "buyer");
        model.addAttribute("error", error != null);
        model.addAttribute("logout", logout != null);
        return "auth/login";
    }

    @GetMapping("/buyer/login")
    public String buyerLogin(Model model) {
        model.addAttribute("role", "buyer");
        return "auth/login";
    }

    @GetMapping("/seller/login")
    public String sellerLogin(Model model) {
        model.addAttribute("role", "seller");
        return "auth/login";
    }

    @GetMapping("/admin/login")
    public String adminLogin(Model model) {
        model.addAttribute("role", "admin");
        return "auth/login";
    }

    @PostMapping("/buyer/login")
    public String buyerLogin(@Valid LoginRequest loginRequest, HttpServletRequest request,
                             RedirectAttributes redirectAttributes) {
        return authenticateAndRedirect(loginRequest, User.Role.BUYER, request, redirectAttributes);
    }

    @PostMapping("/seller/login")
    public String sellerLogin(@Valid LoginRequest loginRequest, HttpServletRequest request,
                              RedirectAttributes redirectAttributes) {
        return authenticateAndRedirect(loginRequest, User.Role.SELLER, request, redirectAttributes);
    }

    @PostMapping("/admin/login")
    public String adminLogin(@Valid LoginRequest loginRequest, HttpServletRequest request,
                             RedirectAttributes redirectAttributes) {
        return authenticateAndRedirect(loginRequest, User.Role.ADMIN, request, redirectAttributes);
    }

    private String authenticateAndRedirect(LoginRequest loginRequest, User.Role expectedRole,
                                           HttpServletRequest request, RedirectAttributes redirectAttributes) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginRequest.getEmail(), loginRequest.getPassword()));
            User.Role actualRole = User.Role.valueOf(authentication.getAuthorities().stream()
                    .map(a -> a.getAuthority().replace("ROLE_", ""))
                    .findFirst()
                    .orElse(""));
            if (actualRole != expectedRole) {
                redirectAttributes.addFlashAttribute("error",
                        "This login page is for " + expectedRole.name().toLowerCase() + " accounts only.");
                return "redirect:/auth/login?role=" + expectedRole.name().toLowerCase();
            }
            SecurityContextHolder.getContext().setAuthentication(authentication);
            request.getSession(true).setAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                    SecurityContextHolder.getContext());
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Invalid email or password.");
            redirectAttributes.addFlashAttribute("email", loginRequest.getEmail());
            return "redirect:/auth/login?role=" + expectedRole.name().toLowerCase() + "&error=true";
        }
        return switch (expectedRole) {
            case BUYER -> "redirect:/buyer/dashboard";
            case SELLER -> "redirect:/seller/dashboard";
            default -> "redirect:/admin/dashboard";
        };
    }

    @GetMapping("/buyer/register")
    public String buyerRegister(Model model) {
        model.addAttribute("role", "buyer");
        model.addAttribute("signup", new SignupRequest());
        return "auth/register";
    }

    @GetMapping("/seller/register")
    public String sellerRegister(Model model) {
        model.addAttribute("role", "seller");
        model.addAttribute("signup", new SignupRequest());
        return "auth/register";
    }

    @PostMapping("/buyer/register")
    public String buyerRegister(@Valid @ModelAttribute("signup") SignupRequest signup, BindingResult bindingResult,
                                RedirectAttributes redirectAttributes, Model model) {
        return register(signup, User.Role.BUYER, bindingResult, redirectAttributes, model);
    }

    @PostMapping("/seller/register")
    public String sellerRegister(@Valid @ModelAttribute("signup") SignupRequest signup, BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes, Model model) {
        return register(signup, User.Role.SELLER, bindingResult, redirectAttributes, model);
    }

    private String register(SignupRequest signup, User.Role role, BindingResult bindingResult,
                            RedirectAttributes redirectAttributes, Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("role", role.name().toLowerCase());
            model.addAttribute("signup", signup);
            return "auth/register";
        }
        if (userRepository.existsByEmail(signup.getEmail())) {
            model.addAttribute("role", role.name().toLowerCase());
            model.addAttribute("signup", signup);
            model.addAttribute("error", "Email is already registered.");
            return "auth/register";
        }
        User user = User.builder()
                .fullName(signup.getFullName())
                .email(signup.getEmail())
                .passwordHash(passwordEncoder.encode(signup.getPassword()))
                .phoneNumber(signup.getPhoneNumber())
                .role(role)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build();
        userRepository.save(user);
        redirectAttributes.addFlashAttribute("message",
                "Registration successful. Please log in as " + role.name().toLowerCase() + ".");
        return "redirect:/auth/login?role=" + role.name().toLowerCase();
    }
}
