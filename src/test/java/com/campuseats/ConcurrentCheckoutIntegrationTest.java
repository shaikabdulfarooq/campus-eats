package com.campuseats;

import com.campuseats.dto.AddressRequest;
import com.campuseats.dto.CheckoutRequest;
import com.campuseats.dto.ProductRequest;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.exception.InsufficientStockException;
import com.campuseats.repository.OrderRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.UserRepository;
import com.campuseats.service.AddressService;
import com.campuseats.service.CartService;
import com.campuseats.service.CheckoutService;
import com.campuseats.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ConcurrentCheckoutIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private ProductService productService;
    @Autowired private CartService cartService;
    @Autowired private AddressService addressService;
    @Autowired private CheckoutService checkoutService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void simultaneousCheckoutsNeverOversellStock() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        User seller = userRepository.save(User.builder()
                .fullName("Concurrent Seller")
                .email("cseller_" + suffix + "@campus.edu")
                .passwordHash(passwordEncoder.encode("secret123"))
                .role(User.Role.SELLER)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());
        User buyerA = userRepository.save(User.builder()
                .fullName("Buyer A")
                .email("buyera_" + suffix + "@campus.edu")
                .passwordHash(passwordEncoder.encode("secret123"))
                .role(User.Role.BUYER)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());
        User buyerB = userRepository.save(User.builder()
                .fullName("Buyer B")
                .email("buyerb_" + suffix + "@campus.edu")
                .passwordHash(passwordEncoder.encode("secret123"))
                .role(User.Role.BUYER)
                .accountStatus(User.AccountStatus.ACTIVE)
                .build());

        AddressRequest reqAddr = new AddressRequest();
        reqAddr.setFullAddress("Dorm 1");
        reqAddr.setCity("Campus");
        reqAddr.setIsDefault(true);
        Long addrA = addressService.addAddress(buyerA.getUserId(), reqAddr).getAddressId();
        Long addrB = addressService.addAddress(buyerB.getUserId(), reqAddr).getAddressId();

        ProductRequest pReq = new ProductRequest();
        pReq.setProductName("Limited Edition Bowl");
        pReq.setPrice(new BigDecimal("10.00"));
        pReq.setAvailableQuantity(10);
        Long productId = productService.createProduct(seller.getUserId(), pReq).getProductId();

        cartService.addItem(buyerA.getUserId(), productId, 7);
        cartService.addItem(buyerB.getUserId(), productId, 7);

        long initialOrderCount = orderRepository.count();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        List<Future<Boolean>> futures = new ArrayList<>();
        futures.add(pool.submit(() -> {
            ready.countDown();
            start.await();
            CheckoutRequest cr = new CheckoutRequest();
            cr.setDeliveryAddressId(addrA);
            cr.setPaymentMethod("COD");
            try {
                checkoutService.placeOrder(buyerA.getUserId(), cr);
                return true;
            } catch (InsufficientStockException e) {
                return false;
            }
        }));
        futures.add(pool.submit(() -> {
            ready.countDown();
            start.await();
            CheckoutRequest cr = new CheckoutRequest();
            cr.setDeliveryAddressId(addrB);
            cr.setPaymentMethod("COD");
            try {
                checkoutService.placeOrder(buyerB.getUserId(), cr);
                return true;
            } catch (InsufficientStockException e) {
                return false;
            }
        }));

        ready.await();
        start.countDown();

        int successes = 0;
        int failures = 0;
        for (Future<Boolean> f : futures) {
            if (Boolean.TRUE.equals(f.get())) {
                successes++;
            } else {
                failures++;
            }
        }
        pool.shutdown();

        assertThat(successes).isEqualTo(1);
        assertThat(failures).isEqualTo(1);

        Product finalProduct = productRepository.findById(productId).orElseThrow();
        assertThat(finalProduct.getAvailableQuantity()).isEqualTo(3);
        assertThat(orderRepository.count()).isEqualTo(initialOrderCount + 1);
    }
}
