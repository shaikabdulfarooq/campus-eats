package com.campuseats;

import com.campuseats.dto.CartDTO;
import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.CheckoutResponse;
import com.campuseats.dto.OrderDTO;
import com.campuseats.dto.ProductRequest;
import com.campuseats.dto.SellerSubOrderDTO;
import com.campuseats.entity.PickupSlot;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.repository.PickupSlotRepository;
import com.campuseats.repository.UserRepository;
import com.campuseats.service.CartService;
import com.campuseats.service.CheckoutService;
import com.campuseats.service.ComboDealService;
import com.campuseats.service.LoyaltyService;
import com.campuseats.service.OrderService;
import com.campuseats.service.ProductService;
import com.campuseats.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CampusEatsPlatformUpgradeIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private PickupSlotRepository pickupSlotRepository;
    @Autowired private ProductService productService;
    @Autowired private CartService cartService;
    @Autowired private CheckoutService checkoutService;
    @Autowired private OrderService orderService;
    @Autowired private LoyaltyService loyaltyService;
    @Autowired private ComboDealService comboDealService;
    @Autowired private UserService userService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void concurrentCheckoutNeverOverbooksPickupSlotCapacity() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        User seller = createUser("Slot Seller", "sseller_" + suffix + "@campus.edu", User.Role.SELLER);
        User buyerA = createUser("Slot Buyer A", "sbuyera_" + suffix + "@campus.edu", User.Role.BUYER);
        User buyerB = createUser("Slot Buyer B", "sbuyerb_" + suffix + "@campus.edu", User.Role.BUYER);

        ProductRequest pReq = new ProductRequest();
        pReq.setProductName("Rapid Samosa");
        pReq.setPrice(new BigDecimal("30.00"));
        pReq.setAvailableQuantity(50);
        pReq.setDietaryType(Product.DietaryType.VEG);
        pReq.setPrepTimeMins(3);
        pReq.setIsRapidReady(true);
        Long productId = productService.createProduct(seller.getUserId(), pReq).getProductId();

        PickupSlot singleCapSlot = pickupSlotRepository.save(PickupSlot.builder()
                .slotDate(LocalDate.now())
                .startTime(LocalTime.of(12, 30))
                .endTime(LocalTime.of(12, 45))
                .label("Test 1-Cap Slot")
                .maxCapacity(1)
                .bookedCount(0)
                .isAsap(false)
                .status(PickupSlot.SlotStatus.OPEN)
                .build());

        cartService.addItem(buyerA.getUserId(), productId, 1);
        cartService.addItem(buyerB.getUserId(), productId, 1);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        List<Future<Boolean>> futures = new ArrayList<>();
        for (Long bId : List.of(buyerA.getUserId(), buyerB.getUserId())) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                CheckoutRequest cr = new CheckoutRequest();
                cr.setSlotId(singleCapSlot.getSlotId());
                cr.setPaymentMethod("COD");
                try {
                    checkoutService.placeOrder(bId, cr);
                    return true;
                } catch (IllegalStateException ex) {
                    return false;
                }
            }));
        }

        ready.await();
        start.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertThat(successes).isEqualTo(1);
        PickupSlot updated = pickupSlotRepository.findById(singleCapSlot.getSlotId()).orElseThrow();
        assertThat(updated.getBookedCount()).isEqualTo(1);
        assertThat(updated.getStatus()).isEqualTo(PickupSlot.SlotStatus.FULL);
    }

    @Test
    void qrOtpVerificationCollectsOrderAndCreditsLoyaltyPoints() {
        String suffix = String.valueOf(System.nanoTime());
        User seller = createUser("QR Seller", "qseller_" + suffix + "@campus.edu", User.Role.SELLER);
        User buyer = createUser("QR Buyer", "qbuyer_" + suffix + "@campus.edu", User.Role.BUYER);
        userService.topUpWallet(buyer.getUserId(), new BigDecimal("500.00"));

        ProductRequest pReq = new ProductRequest();
        pReq.setProductName("Chicken Tikka Bowl");
        pReq.setPrice(new BigDecimal("200.00"));
        pReq.setAvailableQuantity(10);
        pReq.setDietaryType(Product.DietaryType.NON_VEG);
        Long productId = productService.createProduct(seller.getUserId(), pReq).getProductId();

        cartService.addItem(buyer.getUserId(), productId, 1);
        CheckoutRequest cr = new CheckoutRequest();
        cr.setPaymentMethod("CAMPUS_WALLET");
        CheckoutResponse resp = checkoutService.placeOrder(buyer.getUserId(), cr);

        OrderDTO order = orderService.getOrder(buyer.getUserId(), resp.getOrderId());
        assertThat(order.getOrderStatus()).isEqualTo("CONFIRMED");
        assertThat(order.getPickupOtp()).hasSize(6);
        assertThat(order.getQrCodeBase64()).startsWith("data:image/png;base64,");

        SellerSubOrderDTO collected = orderService.verifyAndCollectByTokenOrOtp(seller.getUserId(), order.getPickupOtp());
        assertThat(collected.getSubOrderStatus()).isEqualTo("COLLECTED");

        OrderDTO reloaded = orderService.getOrder(buyer.getUserId(), resp.getOrderId());
        assertThat(reloaded.getOrderStatus()).isEqualTo("COLLECTED");
        assertThat(loyaltyService.getOrCreateAccount(buyer.getUserId()).getPointsBalance()).isEqualTo(20);
    }

    @Test
    void lowWasteDiscountAndComboDealComputeServerSideTotals() {
        String suffix = String.valueOf(System.nanoTime());
        User seller = createUser("Combo Seller", "cseller2_" + suffix + "@campus.edu", User.Role.SELLER);
        User buyer = createUser("Combo Buyer", "cbuyer2_" + suffix + "@campus.edu", User.Role.BUYER);

        ProductRequest p1Req = new ProductRequest();
        p1Req.setProductName("Surplus Paneer Bowl");
        p1Req.setPrice(new BigDecimal("100.00"));
        p1Req.setAvailableQuantity(10);
        p1Req.setDiscountPercent(20); // effective ₹80.00
        p1Req.setIsClosingSpecial(true);
        Long p1Id = productService.createProduct(seller.getUserId(), p1Req).getProductId();

        ProductRequest p2Req = new ProductRequest();
        p2Req.setProductName("Chilled Lime Cooler");
        p2Req.setPrice(new BigDecimal("40.00"));
        p2Req.setAvailableQuantity(10);
        Long p2Id = productService.createProduct(seller.getUserId(), p2Req).getProductId();

        // Regular effective sum = 80 + 40 = 120; combo price = 100 -> ₹20 combo savings
        comboDealService.createCombo(seller.getUserId(), "Closing Bowl + Cooler",
                "Low-waste combo", p1Id, p2Id, new BigDecimal("100.00"));

        cartService.addItem(buyer.getUserId(), p1Id, 1);
        CartDTO cart = cartService.addItem(buyer.getUserId(), p2Id, 1);

        assertThat(cart.getSubtotalBeforeDiscount()).isEqualByComparingTo("120.00");
        assertThat(cart.getComboDiscount()).isEqualByComparingTo("20.00");
        assertThat(cart.getTotal()).isEqualByComparingTo("100.00");

        CheckoutRequest cr = new CheckoutRequest();
        cr.setPaymentMethod("COD");
        CheckoutResponse resp = checkoutService.placeOrder(buyer.getUserId(), cr);
        assertThat(resp.getTotalAmount()).isEqualByComparingTo("100.00");
    }

    private User createUser(String name, String email, User.Role role) {
        return userRepository.save(User.builder()
                .fullName(name)
                .email(email)
                .passwordHash(passwordEncoder.encode("StrongPass@1"))
                .role(role)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());
    }
}
