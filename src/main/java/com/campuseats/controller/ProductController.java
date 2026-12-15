package com.campuseats.controller;

import com.campuseats.dto.ProductDTO;
import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import com.campuseats.service.CartService;
import com.campuseats.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final CartService cartService;
    private final CurrentUserService currentUserService;

    @GetMapping
    public String listProducts(@RequestParam(required = false) String q,
                               @RequestParam(required = false) String category,
                               @RequestParam(defaultValue = "0") int page,
                               Authentication authentication,
                               HttpServletRequest request,
                               Model model) {
        Page<ProductDTO> products = productService.listActiveProducts(
                q, category, PageRequest.of(Math.max(page, 0), 12));
        model.addAttribute("products", products);
        model.addAttribute("categories", productService.listActiveCategories());
        model.addAttribute("q", q != null ? q : "");
        model.addAttribute("selectedCategory", category != null ? category : "");
        attachCartCount(authentication, model);

        if ("true".equals(request.getHeader("HX-Request"))) {
            return "products/list :: productGrid";
        }
        return "products/list";
    }

    @GetMapping("/{id}")
    public String productDetail(@PathVariable Long id, Authentication authentication, Model model) {
        ProductDTO product = productService.getActiveProduct(id);
        model.addAttribute("product", product);
        attachCartCount(authentication, model);
        return "products/detail";
    }

    private void attachCartCount(Authentication authentication, Model model) {
        currentUserService.findUser(authentication)
                .filter(u -> u.getRole() == User.Role.BUYER)
                .ifPresent(u -> model.addAttribute("cartCount",
                        cartService.getValidatedCart(u.getUserId()).getItems().size()));
    }
}
