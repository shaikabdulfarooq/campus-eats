package com.campuseats.controller;

import com.campuseats.dto.ChangePasswordRequest;
import com.campuseats.dto.ProductDTO;
import com.campuseats.dto.ProductRequest;
import com.campuseats.dto.SellerAnalyticsDTO;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.SellerSubOrder;
import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import com.campuseats.service.OrderService;
import com.campuseats.service.ProductService;
import com.campuseats.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/seller")
@PreAuthorize("hasRole('SELLER')")
@RequiredArgsConstructor
public class SellerController {

    private final CurrentUserService currentUserService;
    private final ProductService productService;
    private final OrderService orderService;
    private final UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        User seller = currentUserService.requireUser(authentication);
        SellerAnalyticsDTO analytics = orderService.getSellerAnalytics(seller.getUserId());
        if (analytics == null) {
            analytics = new SellerAnalyticsDTO(BigDecimal.ZERO, 0L, 0L, 0L, 0L);
        }
        List<ProductDTO> lowStock = productService.getLowStockProducts(seller.getUserId());
        if (lowStock == null) {
            lowStock = List.of();
        }
        List<SellerSubOrderDTO> allOrders = orderService.getSellerSubOrders(seller.getUserId());
        List<SellerSubOrderDTO> recentOrders = allOrders != null ? allOrders.stream().limit(6).toList() : List.of();

        model.addAttribute("user", seller);
        model.addAttribute("analytics", analytics);
        model.addAttribute("lowStockProducts", lowStock);
        model.addAttribute("recentOrders", recentOrders);
        return "seller/dashboard";
    }

    @GetMapping("/products")
    public String products(Authentication authentication, Model model) {
        User seller = currentUserService.requireUser(authentication);
        model.addAttribute("products", productService.getSellerProducts(seller.getUserId()));
        model.addAttribute("productRequest", new ProductRequest());
        return "seller/products";
    }

    @PostMapping("/products")
    public String createProduct(@Valid @ModelAttribute("productRequest") ProductRequest productRequest,
                                BindingResult bindingResult,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        User seller = currentUserService.requireUser(authentication);
        if (bindingResult.hasErrors()) {
            model.addAttribute("products", productService.getSellerProducts(seller.getUserId()));
            return "seller/products";
        }
        productService.createProduct(seller.getUserId(), productRequest);
        redirectAttributes.addFlashAttribute("message", "Product created.");
        return "redirect:/seller/products";
    }

    @GetMapping("/products/{productId}/edit")
    public String editProductPage(@PathVariable Long productId, Authentication authentication, Model model) {
        User seller = currentUserService.requireUser(authentication);
        ProductDTO dto = productService.getSellerProduct(seller.getUserId(), productId);
        ProductRequest req = new ProductRequest();
        req.setProductName(dto.getProductName());
        req.setDescription(dto.getDescription());
        req.setPrice(dto.getPrice());
        req.setAvailableQuantity(dto.getAvailableQuantity());
        req.setCategory(dto.getCategory());
        req.setImageUrl(dto.getImageUrl());
        req.setProductStatus(dto.getProductStatus());

        model.addAttribute("product", dto);
        model.addAttribute("productRequest", req);
        return "seller/product-edit";
    }

    @PostMapping("/products/{productId}/edit")
    public String updateProduct(@PathVariable Long productId,
                                @Valid @ModelAttribute("productRequest") ProductRequest productRequest,
                                BindingResult bindingResult,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        User seller = currentUserService.requireUser(authentication);
        if (bindingResult.hasErrors()) {
            model.addAttribute("product", productService.getSellerProduct(seller.getUserId(), productId));
            return "seller/product-edit";
        }
        productService.updateProduct(seller.getUserId(), productId, productRequest);
        redirectAttributes.addFlashAttribute("message", "Product updated.");
        return "redirect:/seller/products";
    }

    @PostMapping("/products/{productId}/toggle")
    public String toggleProduct(@PathVariable Long productId,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User seller = currentUserService.requireUser(authentication);
        productService.toggleProductStatus(seller.getUserId(), productId);
        redirectAttributes.addFlashAttribute("message", "Product status updated.");
        return "redirect:/seller/products";
    }

    @PostMapping("/products/{productId}/delete")
    public String deleteProduct(@PathVariable Long productId,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User seller = currentUserService.requireUser(authentication);
        try {
            productService.deleteProduct(seller.getUserId(), productId);
            redirectAttributes.addFlashAttribute("message", "Product deleted.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error",
                    "Cannot delete product that has existing order history. Deactivate it instead.");
        }
        return "redirect:/seller/products";
    }

    @GetMapping("/orders")
    public String orders(@RequestParam(required = false) String status,
                         Authentication authentication,
                         Model model) {
        User seller = currentUserService.requireUser(authentication);
        List<SellerSubOrderDTO> orders;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            SellerSubOrder.SubOrderStatus parsed = SellerSubOrder.SubOrderStatus.valueOf(status.toUpperCase());
            orders = orderService.getSellerSubOrdersByStatus(seller.getUserId(), parsed);
        } else {
            orders = orderService.getSellerSubOrders(seller.getUserId());
        }
        model.addAttribute("orders", orders);
        model.addAttribute("selectedStatus", status != null ? status.toUpperCase() : "ALL");
        return "seller/orders";
    }

    @PostMapping("/orders/{subOrderId}/status")
    public String updateOrderStatus(@PathVariable Long subOrderId,
                                    @RequestParam String status,
                                    Authentication authentication,
                                    RedirectAttributes redirectAttributes) {
        User seller = currentUserService.requireUser(authentication);
        try {
            orderService.updateSubOrderStatus(seller.getUserId(), subOrderId, status);
            redirectAttributes.addFlashAttribute("message", "Order status updated to " + status + ".");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/seller/orders";
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        User seller = currentUserService.requireUser(authentication);
        model.addAttribute("user", seller);
        return "seller/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam String fullName,
                                @RequestParam(required = false) String phoneNumber,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User seller = currentUserService.requireUser(authentication);
        try {
            userService.updateProfile(seller.getUserId(), fullName, phoneNumber);
            redirectAttributes.addFlashAttribute("message", "Profile updated.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/seller/profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(@Valid @ModelAttribute ChangePasswordRequest changePasswordRequest,
                                 BindingResult bindingResult,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        User seller = currentUserService.requireUser(authentication);
        if (bindingResult.hasErrors()) {
            String msg = bindingResult.getFieldErrors().stream()
                    .findFirst()
                    .map(e -> e.getDefaultMessage())
                    .orElse("Invalid password.");
            redirectAttributes.addFlashAttribute("error", msg);
            return "redirect:/seller/profile";
        }
        try {
            userService.changePassword(seller.getUserId(),
                    changePasswordRequest.getCurrentPassword(),
                    changePasswordRequest.getNewPassword());
            redirectAttributes.addFlashAttribute("message", "Password updated.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/seller/profile";
    }
}
