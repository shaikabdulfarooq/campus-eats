package com.campuseats;

import com.campuseats.dto.AddressRequest;
import com.campuseats.dto.CartDTO;
import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.CheckoutResponse;
import com.campuseats.dto.OrderDTO;
import com.campuseats.dto.ProductRequest;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.exception.InsufficientStockException;
import com.campuseats.exception.InvalidOrderTransitionException;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.UserRepository;
import com.campuseats.service.AddressService;
import com.campuseats.service.CartService;
import com.campuseats.service.CheckoutService;
import com.campuseats.service.OrderService;
import com.campuseats.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class CartAndOrderLifecycleIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductService productService;
    @Autowired private CartService cartService;
    @Autowired private AddressService addressService;
    @Autowired private CheckoutService checkoutService;
    @Autowired private OrderService orderService;
    @Autowired private PasswordEncoder passwordEncoder;

    private User buyer;
    private User seller1;
    private User seller2;
    private Long addressId;

    @BeforeEach
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());
        buyer = userRepository.save(User.builder()
                .fullName("Test Buyer")
                .email("buyer_" + suffix + "@campus.edu")
                .passwordHash(passwordEncoder.encode("secret123"))
                .role(User.Role.BUYER)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());
        seller1 = userRepository.save(User.builder()
                .fullName("Seller One")
                .email("seller1_" + suffix + "@campus.edu")
                .passwordHash(passwordEncoder.encode("secret123"))
                .role(User.Role.SELLER)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());
        seller2 = userRepository.save(User.builder()
                .fullName("Seller Two")
                .email("seller2_" + suffix + "@campus.edu")
                .passwordHash(passwordEncoder.encode("secret123"))
                .role(User.Role.SELLER)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());

        AddressRequest addr = new AddressRequest();
        addr.setFullAddress("Dorm Hall 4, Room 210");
        addr.setCity("Campusville");
        addr.setIsDefault(true);
        addressId = addressService.addAddress(buyer.getUserId(), addr).getAddressId();
    }

    @Test
    void cartDoesNotDeductStockAndFlagsStaleItems() {
        ProductRequest req = new ProductRequest();
        req.setProductName("Iced Matcha");
        req.setPrice(new BigDecimal("5.00"));
        req.setAvailableQuantity(10);
        var product = productService.createProduct(seller1.getUserId(), req);

        CartDTO cart = cartService.addItem(buyer.getUserId(), product.getProductId(), 4);
        assertThat(cart.isHasStaleItems()).isFalse();
        assertThat(productRepository.findById(product.getProductId()).orElseThrow().getAvailableQuantity())
                .isEqualTo(10);

        // Reduce stock below cart quantity
        ProductRequest reduce = new ProductRequest();
        reduce.setProductName("Iced Matcha");
        reduce.setPrice(new BigDecimal("5.00"));
        reduce.setAvailableQuantity(2);
        productService.updateProduct(seller1.getUserId(), product.getProductId(), reduce);

        CartDTO staleCart = cartService.getValidatedCart(buyer.getUserId());
        assertThat(staleCart.isHasStaleItems()).isTrue();
        assertThat(staleCart.getItems().get(0).isStockOk()).isFalse();

        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setDeliveryAddressId(addressId);
        checkout.setPaymentMethod("COD");
        assertThatThrownBy(() -> checkoutService.placeOrder(buyer.getUserId(), checkout))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void multiSellerCheckoutSplitsSubOrdersAndLifecycleRestoresStock() {
        ProductRequest r1 = new ProductRequest();
        r1.setProductName("Bento Box");
        r1.setPrice(new BigDecimal("12.00"));
        r1.setAvailableQuantity(8);
        var p1 = productService.createProduct(seller1.getUserId(), r1);

        ProductRequest r2 = new ProductRequest();
        r2.setProductName("Green Tea");
        r2.setPrice(new BigDecimal("3.00"));
        r2.setAvailableQuantity(12);
        var p2 = productService.createProduct(seller2.getUserId(), r2);

        cartService.addItem(buyer.getUserId(), p1.getProductId(), 2);
        cartService.addItem(buyer.getUserId(), p2.getProductId(), 3);

        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setDeliveryAddressId(addressId);
        checkout.setPaymentMethod("COD");
        CheckoutResponse resp = checkoutService.placeOrder(buyer.getUserId(), checkout);

        assertThat(resp.getTotalAmount()).isEqualByComparingTo("33.00");
        assertThat(resp.getSubOrders()).hasSize(2);
        assertThat(productRepository.findById(p1.getProductId()).orElseThrow().getAvailableQuantity()).isEqualTo(6);
        assertThat(productRepository.findById(p2.getProductId()).orElseThrow().getAvailableQuantity()).isEqualTo(9);

        // Seller 1 sees only Seller 1's sub-order
        List<SellerSubOrderDTO> s1Orders = orderService.getSellerSubOrders(seller1.getUserId());
        List<SellerSubOrderDTO> s2Orders = orderService.getSellerSubOrders(seller2.getUserId());
        assertThat(s1Orders).hasSize(1);
        assertThat(s2Orders).hasSize(1);
        assertThat(s1Orders.get(0).getTotalAmount()).isEqualByComparingTo("24.00");
        assertThat(s2Orders.get(0).getTotalAmount()).isEqualByComparingTo("9.00");

        // Invalid jump PENDING -> DELIVERED rejected
        assertThatThrownBy(() -> orderService.updateSubOrderStatus(
                seller1.getUserId(), s1Orders.get(0).getSubOrderId(), "DELIVERED"))
                .isInstanceOf(InvalidOrderTransitionException.class);

        // Valid transition PENDING -> CONFIRMED -> PROCESSING -> SHIPPED -> OUT_FOR_DELIVERY -> DELIVERED
        orderService.updateSubOrderStatus(seller1.getUserId(), s1Orders.get(0).getSubOrderId(), "CONFIRMED");
        orderService.updateSubOrderStatus(seller1.getUserId(), s1Orders.get(0).getSubOrderId(), "PROCESSING");
        orderService.updateSubOrderStatus(seller1.getUserId(), s1Orders.get(0).getSubOrderId(), "SHIPPED");
        orderService.updateSubOrderStatus(seller1.getUserId(), s1Orders.get(0).getSubOrderId(), "OUT_FOR_DELIVERY");
        SellerSubOrderDTO delivered = orderService.updateSubOrderStatus(
                seller1.getUserId(), s1Orders.get(0).getSubOrderId(), "DELIVERED");
        assertThat(delivered.getSubOrderStatus()).isEqualTo("DELIVERED");

        // Seller 2 rejects their PENDING sub-order -> stock restored to 12
        orderService.updateSubOrderStatus(seller2.getUserId(), s2Orders.get(0).getSubOrderId(), "REJECTED");
        assertThat(productRepository.findById(p2.getProductId()).orElseThrow().getAvailableQuantity()).isEqualTo(12);
    }

    @Test
    void buyerCancellingPendingOrderRestoresStock() {
        ProductRequest r1 = new ProductRequest();
        r1.setProductName("Wrap");
        r1.setPrice(new BigDecimal("8.00"));
        r1.setAvailableQuantity(10);
        var p1 = productService.createProduct(seller1.getUserId(), r1);

        cartService.addItem(buyer.getUserId(), p1.getProductId(), 4);
        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setDeliveryAddressId(addressId);
        checkout.setPaymentMethod("COD");
        CheckoutResponse resp = checkoutService.placeOrder(buyer.getUserId(), checkout);
        assertThat(productRepository.findById(p1.getProductId()).orElseThrow().getAvailableQuantity()).isEqualTo(6);

        OrderDTO cancelled = orderService.cancelOrder(buyer.getUserId(), resp.getOrderId());
        assertThat(cancelled.getOrderStatus()).isEqualTo("CANCELLED");
        assertThat(productRepository.findById(p1.getProductId()).orElseThrow().getAvailableQuantity()).isEqualTo(10);
    }
}
