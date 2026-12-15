package com.campuseats.controller;

import com.campuseats.dto.AddressDTO;
import com.campuseats.dto.AddressRequest;
import com.campuseats.dto.CartDTO;
import com.campuseats.dto.ChangePasswordRequest;
import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.CheckoutResponse;
import com.campuseats.dto.OrderDTO;
import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import com.campuseats.service.AddressService;
import com.campuseats.service.CartService;
import com.campuseats.service.CheckoutService;
import com.campuseats.service.OrderService;
import com.campuseats.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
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

import java.util.List;

@Controller
@RequestMapping("/buyer")
@PreAuthorize("hasRole('BUYER')")
@RequiredArgsConstructor
public class BuyerController {

    private final CurrentUserService currentUserService;
    private final CartService cartService;
    private final AddressService addressService;
    private final CheckoutService checkoutService;
    private final OrderService orderService;
    private final UserService userService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        User buyer = currentUserService.requireUser(authentication);
        List<OrderDTO> orders = orderService.getBuyerOrders(buyer.getUserId());
        if (orders == null) {
            orders = List.of();
        }
        List<AddressDTO> addresses = addressService.listAddresses(buyer.getUserId());
        if (addresses == null) {
            addresses = List.of();
        }
        CartDTO cart = cartService.getValidatedCart(buyer.getUserId());
        if (cart == null) {
            cart = new CartDTO();
        }

        long activeOrdersCount = orders.stream()
                .filter(o -> !"DELIVERED".equals(o.getOrderStatus())
                        && !"CANCELLED".equals(o.getOrderStatus())
                        && !"FAILED".equals(o.getOrderStatus()))
                .count();

        int cartCount = cart.getItems() != null ? cart.getItems().size() : 0;

        model.addAttribute("user", buyer);
        model.addAttribute("orders", orders.stream().limit(5).toList());
        model.addAttribute("totalOrders", orders.size());
        model.addAttribute("activeOrdersCount", activeOrdersCount);
        model.addAttribute("addresses", addresses);
        model.addAttribute("cart", cart);
        model.addAttribute("cartCount", cartCount);
        return "buyer/dashboard";
    }

    @GetMapping("/cart")
    public String viewCart(Authentication authentication, Model model) {
        User buyer = currentUserService.requireUser(authentication);
        CartDTO cart = cartService.getValidatedCart(buyer.getUserId());
        model.addAttribute("cart", cart);
        model.addAttribute("cartCount", cart.getItems().size());
        return "buyer/cart";
    }

    @PostMapping("/cart/add")
    public String addToCart(@RequestParam Long productId,
                            @RequestParam(defaultValue = "1") Integer quantity,
                            Authentication authentication,
                            HttpServletRequest request,
                            RedirectAttributes redirectAttributes,
                            Model model) {
        User buyer = currentUserService.requireUser(authentication);
        CartDTO cart = cartService.addItem(buyer.getUserId(), productId, Math.max(1, quantity));
        if ("true".equals(request.getHeader("HX-Request"))) {
            model.addAttribute("cartCount", cart.getItems().size());
            model.addAttribute("addedProductId", productId);
            return "fragments/cart-feedback :: addedToast";
        }
        redirectAttributes.addFlashAttribute("message", "Item added to cart.");
        return "redirect:/buyer/cart";
    }

    @PostMapping("/cart/update/{cartItemId}")
    public String updateCartItem(@PathVariable Long cartItemId,
                                 @RequestParam Integer quantity,
                                 Authentication authentication,
                                 HttpServletRequest request,
                                 RedirectAttributes redirectAttributes,
                                 Model model) {
        User buyer = currentUserService.requireUser(authentication);
        CartDTO cart;
        if (quantity == null || quantity <= 0) {
            cart = cartService.removeItem(buyer.getUserId(), cartItemId);
        } else {
            cart = cartService.updateItem(buyer.getUserId(), cartItemId, quantity);
        }
        if ("true".equals(request.getHeader("HX-Request"))) {
            model.addAttribute("cart", cart);
            return "buyer/cart :: cartContent";
        }
        redirectAttributes.addFlashAttribute("message", "Cart updated.");
        return "redirect:/buyer/cart";
    }

    @PostMapping("/cart/remove/{cartItemId}")
    public String removeCartItem(@PathVariable Long cartItemId,
                                 Authentication authentication,
                                 HttpServletRequest request,
                                 RedirectAttributes redirectAttributes,
                                 Model model) {
        User buyer = currentUserService.requireUser(authentication);
        CartDTO cart = cartService.removeItem(buyer.getUserId(), cartItemId);
        if ("true".equals(request.getHeader("HX-Request"))) {
            model.addAttribute("cart", cart);
            return "buyer/cart :: cartContent";
        }
        redirectAttributes.addFlashAttribute("message", "Item removed from cart.");
        return "redirect:/buyer/cart";
    }

    @GetMapping("/checkout")
    public String checkoutPage(Authentication authentication, Model model) {
        User buyer = currentUserService.requireUser(authentication);
        CartDTO cart = cartService.getValidatedCart(buyer.getUserId());
        if (cart.getItems().isEmpty()) {
            return "redirect:/buyer/cart";
        }
        List<AddressDTO> addresses = addressService.listAddresses(buyer.getUserId());
        model.addAttribute("cart", cart);
        model.addAttribute("cartCount", cart.getItems().size());
        model.addAttribute("addresses", addresses);
        model.addAttribute("addressRequest", new AddressRequest());
        return "buyer/checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(@RequestParam(required = false) Long deliveryAddressId,
                             @RequestParam(defaultValue = "COD") String paymentMethod,
                             @RequestParam(required = false) String fullAddress,
                             @RequestParam(required = false) String city,
                             @RequestParam(required = false) String state,
                             @RequestParam(required = false) String postalCode,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        try {
            Long addressId = deliveryAddressId;
            if (addressId == null && fullAddress != null && !fullAddress.isBlank() && city != null && !city.isBlank()) {
                AddressRequest addrReq = new AddressRequest();
                addrReq.setFullAddress(fullAddress.trim());
                addrReq.setCity(city.trim());
                addrReq.setState(state);
                addrReq.setPostalCode(postalCode);
                addrReq.setIsDefault(true);
                addressId = addressService.addAddress(buyer.getUserId(), addrReq).getAddressId();
            }
            if (addressId == null) {
                redirectAttributes.addFlashAttribute("error", "Please select or enter a delivery address.");
                return "redirect:/buyer/checkout";
            }
            CheckoutRequest req = new CheckoutRequest();
            req.setDeliveryAddressId(addressId);
            req.setPaymentMethod(paymentMethod);
            CheckoutResponse response = checkoutService.placeOrder(buyer.getUserId(), req);
            redirectAttributes.addFlashAttribute("message",
                    "Order " + response.getOrderNumber() + " placed successfully!");
            return "redirect:/buyer/orders/" + response.getOrderId();
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/buyer/checkout";
        }
    }

    @GetMapping("/orders")
    public String listOrders(Authentication authentication, Model model) {
        User buyer = currentUserService.requireUser(authentication);
        model.addAttribute("orders", orderService.getBuyerOrders(buyer.getUserId()));
        model.addAttribute("cartCount", cartService.getValidatedCart(buyer.getUserId()).getItems().size());
        return "buyer/orders";
    }

    @GetMapping("/orders/{orderId}")
    public String orderDetail(@PathVariable Long orderId, Authentication authentication, Model model) {
        User buyer = currentUserService.requireUser(authentication);
        OrderDTO order = orderService.getOrder(buyer.getUserId(), orderId);
        model.addAttribute("order", order);
        model.addAttribute("cartCount", cartService.getValidatedCart(buyer.getUserId()).getItems().size());
        return "buyer/order-detail";
    }

    @PostMapping("/orders/{orderId}/cancel")
    public String cancelOrder(@PathVariable Long orderId,
                              Authentication authentication,
                              RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        try {
            orderService.cancelOrder(buyer.getUserId(), orderId);
            redirectAttributes.addFlashAttribute("message", "Order cancelled and stock restored.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/buyer/orders/" + orderId;
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        User buyer = currentUserService.requireUser(authentication);
        model.addAttribute("user", buyer);
        model.addAttribute("addresses", addressService.listAddresses(buyer.getUserId()));
        model.addAttribute("addressRequest", new AddressRequest());
        model.addAttribute("cartCount", cartService.getValidatedCart(buyer.getUserId()).getItems().size());
        return "buyer/profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(@RequestParam String fullName,
                                @RequestParam(required = false) String phoneNumber,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        try {
            userService.updateProfile(buyer.getUserId(), fullName, phoneNumber);
            redirectAttributes.addFlashAttribute("message", "Profile updated.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/buyer/profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(@Valid @ModelAttribute ChangePasswordRequest changePasswordRequest,
                                 BindingResult bindingResult,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        if (bindingResult.hasErrors()) {
            String msg = bindingResult.getFieldErrors().stream()
                    .findFirst()
                    .map(e -> e.getDefaultMessage())
                    .orElse("Invalid password.");
            redirectAttributes.addFlashAttribute("error", msg);
            return "redirect:/buyer/profile";
        }
        try {
            userService.changePassword(buyer.getUserId(),
                    changePasswordRequest.getCurrentPassword(),
                    changePasswordRequest.getNewPassword());
            redirectAttributes.addFlashAttribute("message", "Password updated.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/buyer/profile";
    }

    @PostMapping("/addresses")
    public String addAddress(@Valid @ModelAttribute("addressRequest") AddressRequest addressRequest,
                             BindingResult bindingResult,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("error", "Please fill in all required address fields.");
            return "redirect:/buyer/profile";
        }
        addressService.addAddress(buyer.getUserId(), addressRequest);
        redirectAttributes.addFlashAttribute("message", "Address saved.");
        return "redirect:/buyer/profile";
    }

    @PostMapping("/addresses/{addressId}/delete")
    public String deleteAddress(@PathVariable Long addressId,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        try {
            addressService.deleteAddress(buyer.getUserId(), addressId);
            redirectAttributes.addFlashAttribute("message", "Address removed.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", "Cannot delete an address used by an existing order.");
        }
        return "redirect:/buyer/profile";
    }
}
