package com.campuseats.controller.api;

import com.campuseats.dto.ProductDTO;
import com.campuseats.dto.ProductRequest;
import com.campuseats.dto.SellerAnalyticsDTO;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import com.campuseats.service.OrderService;
import com.campuseats.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/seller")
@PreAuthorize("hasRole('SELLER')")
@RequiredArgsConstructor
public class SellerApiController {

    private final CurrentUserService currentUserService;
    private final ProductService productService;
    private final OrderService orderService;

    @GetMapping("/analytics")
    public SellerAnalyticsDTO analytics(Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        return orderService.getSellerAnalytics(seller.getUserId());
    }

    @GetMapping("/products")
    public List<ProductDTO> listProducts(Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        return productService.getSellerProducts(seller.getUserId());
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDTO createProduct(@Valid @RequestBody ProductRequest request, Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        return productService.createProduct(seller.getUserId(), request);
    }

    @PutMapping("/products/{productId}")
    public ProductDTO updateProduct(@PathVariable Long productId,
                                    @Valid @RequestBody ProductRequest request,
                                    Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        return productService.updateProduct(seller.getUserId(), productId, request);
    }

    @PatchMapping("/products/{productId}/toggle")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void toggleProduct(@PathVariable Long productId, Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        productService.toggleProductStatus(seller.getUserId(), productId);
    }

    @DeleteMapping("/products/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long productId, Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        productService.deleteProduct(seller.getUserId(), productId);
    }

    @GetMapping("/orders")
    public List<SellerSubOrderDTO> listOrders(Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        return orderService.getSellerSubOrders(seller.getUserId());
    }

    @PatchMapping("/orders/{subOrderId}/status")
    public SellerSubOrderDTO updateOrderStatus(@PathVariable Long subOrderId,
                                               @RequestParam String status,
                                               Authentication authentication) {
        User seller = currentUserService.requireUser(authentication);
        return orderService.updateSubOrderStatus(seller.getUserId(), subOrderId, status);
    }
}
