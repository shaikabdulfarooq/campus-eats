package com.campuseats.controller.api;

import com.campuseats.dto.AddToCartRequest;
import com.campuseats.dto.AddressDTO;
import com.campuseats.dto.AddressRequest;
import com.campuseats.dto.CartDTO;
import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.CheckoutResponse;
import com.campuseats.dto.OrderDTO;
import com.campuseats.dto.UpdateCartItemRequest;
import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import com.campuseats.service.AddressService;
import com.campuseats.service.CartService;
import com.campuseats.service.CheckoutService;
import com.campuseats.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/buyer")
@PreAuthorize("hasRole('BUYER')")
@RequiredArgsConstructor
public class BuyerApiController {

    private final CurrentUserService currentUserService;
    private final CartService cartService;
    private final AddressService addressService;
    private final CheckoutService checkoutService;
    private final OrderService orderService;

    @GetMapping("/cart")
    public CartDTO getCart(Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return cartService.getValidatedCart(buyer.getUserId());
    }

    @PostMapping("/cart/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartDTO addToCart(@Valid @RequestBody AddToCartRequest request, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return cartService.addItem(buyer.getUserId(), request.getProductId(), request.getQuantity());
    }

    @PutMapping("/cart/items/{cartItemId}")
    public CartDTO updateCartItem(@PathVariable Long cartItemId,
                                  @Valid @RequestBody UpdateCartItemRequest request,
                                  Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return cartService.updateItem(buyer.getUserId(), cartItemId, request.getQuantity());
    }

    @DeleteMapping("/cart/items/{cartItemId}")
    public CartDTO removeCartItem(@PathVariable Long cartItemId, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return cartService.removeItem(buyer.getUserId(), cartItemId);
    }

    @GetMapping("/addresses")
    public List<AddressDTO> listAddresses(Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return addressService.listAddresses(buyer.getUserId());
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    public AddressDTO addAddress(@Valid @RequestBody AddressRequest request, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return addressService.addAddress(buyer.getUserId(), request);
    }

    @DeleteMapping("/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(@PathVariable Long addressId, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        addressService.deleteAddress(buyer.getUserId(), addressId);
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public CheckoutResponse checkout(@Valid @RequestBody CheckoutRequest request, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return checkoutService.placeOrder(buyer.getUserId(), request);
    }

    @GetMapping("/orders")
    public List<OrderDTO> listOrders(Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return orderService.getBuyerOrders(buyer.getUserId());
    }

    @GetMapping("/orders/{orderId}")
    public OrderDTO getOrder(@PathVariable Long orderId, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return orderService.getOrder(buyer.getUserId(), orderId);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public OrderDTO cancelOrder(@PathVariable Long orderId, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        return orderService.cancelOrder(buyer.getUserId(), orderId);
    }
}
