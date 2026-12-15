package com.campuseats;

import com.campuseats.dto.ProductRequest;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.CartRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.UserRepository;
import com.campuseats.security.CustomOidcUserService;
import com.campuseats.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthAndRbacIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private CustomOidcUserService customOidcUserService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User sellerA;
    private User sellerB;

    @BeforeEach
    void setUp() {
        sellerA = userRepository.findByEmail("sellera_rbac@campus.edu").orElseGet(() ->
                userRepository.save(User.builder()
                        .fullName("Seller A")
                        .email("sellera_rbac@campus.edu")
                        .passwordHash(passwordEncoder.encode("secret123"))
                        .role(User.Role.SELLER)
                        .accountStatus(User.AccountStatus.ACTIVE)
                        .build()));
        sellerB = userRepository.findByEmail("sellerb_rbac@campus.edu").orElseGet(() ->
                userRepository.save(User.builder()
                        .fullName("Seller B")
                        .email("sellerb_rbac@campus.edu")
                        .passwordHash(passwordEncoder.encode("secret123"))
                        .role(User.Role.SELLER)
                        .accountStatus(User.AccountStatus.ACTIVE)
                        .build()));
    }

    @Test
    void buyerRegistrationHashesPasswordAndLogsIn() throws Exception {
        String email = "newbuyer_" + System.nanoTime() + "@campus.edu";
        String strongPassword = "Password@123";
        mockMvc.perform(post("/auth/buyer/register")
                        .with(csrf())
                        .param("fullName", "New Buyer")
                        .param("email", email)
                        .param("password", strongPassword)
                        .param("phoneNumber", "555-0199"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login?role=buyer"));

        User saved = userRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(User.Role.BUYER);
        assertThat(saved.getPasswordHash()).isNotEqualTo(strongPassword);
        assertThat(passwordEncoder.matches(strongPassword, saved.getPasswordHash())).isTrue();

        MvcResult loginResult = mockMvc.perform(post("/auth/buyer/login")
                        .with(csrf())
                        .param("email", email)
                        .param("password", strongPassword))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/buyer/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mockMvc.perform(get("/buyer/dashboard").session(session))
                .andExpect(status().isOk());
    }

    @Test
    void weakPasswordsAreRejectedOnRegistration() throws Exception {
        for (String weakPassword : List.of("weak1!", "password@123", "Password@", "Password123", "Pass@1")) {
            String email = "weak_" + System.nanoTime() + "@campus.edu";
            mockMvc.perform(post("/auth/buyer/register")
                            .with(csrf())
                            .param("fullName", "Weak Password User")
                            .param("email", email)
                            .param("password", weakPassword)
                            .param("phoneNumber", "555-0199"))
                    .andExpect(status().isOk());
            assertThat(userRepository.findByEmail(email)).isEmpty();
        }
    }

    @Test
    void customOidcUserServiceAutoProvisionsGoogleUserAndLoadsBuyerDashboard() throws Exception {
        String email = "googlebuyer_" + System.nanoTime() + "@gmail.com";
        OidcIdToken idToken = new OidcIdToken(
                "mock-token-value",
                Instant.now(),
                Instant.now().plusSeconds(300),
                Map.of(
                        "sub", "google-sub-12345",
                        "email", email,
                        "name", "Google Campus Buyer"
                ));
        OidcUser rawOidcUser = new DefaultOidcUser(List.of(), idToken, "sub");
        OidcUser provisioned = customOidcUserService.buildPrincipal(rawOidcUser);

        User saved = userRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getAuthProvider()).isEqualTo(User.AuthProvider.GOOGLE);
        assertThat(saved.getProviderId()).isEqualTo("google-sub-12345");
        assertThat(saved.getRole()).isEqualTo(User.Role.BUYER);
        assertThat(cartRepository.findByBuyerId(saved.getUserId())).isPresent();

        mockMvc.perform(get("/buyer/dashboard")
                        .with(oidcLogin().oidcUser(provisioned)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "buyer@campus.edu", roles = "BUYER")
    void buyerBlockedFromSellerRoutes() throws Exception {
        mockMvc.perform(get("/seller/dashboard"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/api/seller/products"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "seller@campus.edu", roles = "SELLER")
    void sellerBlockedFromBuyerRoutes() throws Exception {
        mockMvc.perform(get("/buyer/cart"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/api/buyer/cart"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sellerCannotModifyAnotherSellersProduct() {
        ProductRequest req = new ProductRequest();
        req.setProductName("Seller A Sandwich");
        req.setPrice(new BigDecimal("6.50"));
        req.setAvailableQuantity(15);
        req.setCategory("Sandwiches");
        var created = productService.createProduct(sellerA.getUserId(), req);

        ProductRequest updateReq = new ProductRequest();
        updateReq.setProductName("Hijacked");
        updateReq.setPrice(new BigDecimal("1.00"));
        updateReq.setAvailableQuantity(1);

        assertThatThrownBy(() -> productService.updateProduct(sellerB.getUserId(), created.getProductId(), updateReq))
                .isInstanceOf(UnauthorizedAccessException.class);
        assertThatThrownBy(() -> productService.toggleProductStatus(sellerB.getUserId(), created.getProductId()))
                .isInstanceOf(UnauthorizedAccessException.class);
        assertThatThrownBy(() -> productService.deleteProduct(sellerB.getUserId(), created.getProductId()))
                .isInstanceOf(UnauthorizedAccessException.class);

        Product unchanged = productRepository.findById(created.getProductId()).orElseThrow();
        assertThat(unchanged.getProductName()).isEqualTo("Seller A Sandwich");
    }
}
