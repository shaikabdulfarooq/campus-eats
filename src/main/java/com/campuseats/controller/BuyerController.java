package com.campuseats.controller;

import com.campuseats.dto.AddressDTO;
import com.campuseats.dto.AddressRequest;
import com.campuseats.dto.CartDTO;
import com.campuseats.dto.ChangePasswordRequest;
import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.CheckoutResponse;
import com.campuseats.dto.OrderDTO;
import com.campuseats.dto.ProductDTO;
import com.campuseats.entity.ComboDeal;
import com.campuseats.entity.User;
import com.campuseats.security.CurrentUserService;
import com.campuseats.service.AddressService;
import com.campuseats.service.CartService;
import com.campuseats.service.CheckoutService;
import com.campuseats.service.ComboDealService;
import com.campuseats.service.KitchenSseService;
import com.campuseats.service.LoyaltyService;
import com.campuseats.service.OrderService;
import com.campuseats.service.ProductService;
import com.campuseats.service.ReviewService;
import com.campuseats.service.SlotService;
import com.campuseats.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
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
    private final ProductService productService;
    private final UserService userService;
    private final SlotService slotService;
    private final LoyaltyService loyaltyService;
    private final ComboDealService comboDealService;
    private final ReviewService reviewService;
    private final KitchenSseService kitchenSseService;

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

        List<ProductDTO> featuredProducts = productService.getAllActiveProducts();
        if (featuredProducts == null) {
            featuredProducts = List.of();
        }

        model.addAttribute("user", buyer);
        model.addAttribute("orders", orders.stream().limit(5).toList());
        model.addAttribute("totalOrders", orders.size());
        model.addAttribute("activeOrdersCount", activeOrdersCount);
        model.addAttribute("addresses", addresses);
        model.addAttribute("cart", cart);
        model.addAttribute("cartCount", cartCount);
        model.addAttribute("products", featuredProducts);
        model.addAttribute("featuredProducts", featuredProducts);
        model.addAttribute("comboDeals", comboDealService.listActiveCombos());
        model.addAttribute("loyaltyAccount", loyaltyService.getOrCreateAccount(buyer.getUserId()));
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
                            @RequestParam(required = false) List<String> addons,
                            Authentication authentication,
                            HttpServletRequest request,
                            RedirectAttributes redirectAttributes,
                            Model model) {
        User buyer = currentUserService.requireUser(authentication);
        CartDTO cart = cartService.addItem(buyer.getUserId(), productId, Math.max(1, quantity), addons);
        if ("true".equals(request.getHeader("HX-Request"))) {
            model.addAttribute("cartCount", cart.getItems().size());
            model.addAttribute("addedProductId", productId);
            return "fragments/cart-feedback :: addedToast";
        }
        redirectAttributes.addFlashAttribute("message", "Item added to cart.");
        return "redirect:/buyer/cart";
    }

    @PostMapping("/cart/add-combo/{comboId}")
    public String addComboToCart(@PathVariable Long comboId,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        ComboDeal deal = comboDealService.getCombo(comboId);
        cartService.addItem(buyer.getUserId(), deal.getPrimaryProductId(), 1);
        cartService.addItem(buyer.getUserId(), deal.getSecondaryProductId(), 1);
        redirectAttributes.addFlashAttribute("message", "Combo '" + deal.getTitle() + "' added to cart with bundle savings!");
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
        model.addAttribute("slots", slotService.getAvailableSlotsForToday());
        model.addAttribute("walletBalance", buyer.getCampusWalletBalance() != null ? buyer.getCampusWalletBalance() : BigDecimal.ZERO);
        model.addAttribute("loyaltyPoints", loyaltyService.getOrCreateAccount(buyer.getUserId()).getPointsBalance());
        model.addAttribute("addressRequest", new AddressRequest());
        return "buyer/checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(@RequestParam(required = false) Long deliveryAddressId,
                             @RequestParam(required = false) Long slotId,
                             @RequestParam(defaultValue = "0") Integer redeemPoints,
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
            if (addressId == null && slotId == null) {
                redirectAttributes.addFlashAttribute("error", "Please select a pickup slot or delivery address.");
                return "redirect:/buyer/checkout";
            }
            CheckoutRequest req = new CheckoutRequest();
            req.setDeliveryAddressId(addressId);
            req.setSlotId(slotId);
            req.setRedeemPoints(redeemPoints);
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

    @GetMapping(value = "/orders/{orderId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamOrderStatus(@PathVariable Long orderId, Authentication authentication) {
        User buyer = currentUserService.requireUser(authentication);
        orderService.getOrder(buyer.getUserId(), orderId); // verifies ownership
        return kitchenSseService.subscribeOrder(orderId);
    }

    @PostMapping("/orders/{orderId}/review")
    public String submitReview(@PathVariable Long orderId,
                               @RequestParam Long productId,
                               @RequestParam Integer rating,
                               @RequestParam(required = false) String comment,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        try {
            reviewService.submitReview(buyer.getUserId(), orderId, productId, rating, comment);
            redirectAttributes.addFlashAttribute("message", "Thank you for reviewing your dish!");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/buyer/orders/" + orderId;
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
        model.addAttribute("loyaltyAccount", loyaltyService.getOrCreateAccount(buyer.getUserId()));
        model.addAttribute("cartCount", cartService.getValidatedCart(buyer.getUserId()).getItems().size());
        return "buyer/profile";
    }

    @PostMapping("/wallet/topup")
    public String topUpWallet(@RequestParam(defaultValue = "500") BigDecimal amount,
                              Authentication authentication,
                              RedirectAttributes redirectAttributes) {
        User buyer = currentUserService.requireUser(authentication);
        try {
            BigDecimal newBal = userService.topUpWallet(buyer.getUserId(), amount);
            redirectAttributes.addFlashAttribute("message", "Campus Wallet topped up! New balance: ₹" + newBal);
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/buyer/profile";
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
