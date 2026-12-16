package com.campuseats.config;

import com.campuseats.entity.ComboDeal;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.repository.ComboDealRepository;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class CanteenCatalogSeeder implements CommandLineRunner {

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ComboDealRepository comboDealRepository;
    private final PasswordEncoder passwordEncoder;

    public record CatalogItem(
            String name,
            String category,
            BigDecimal price,
            int quantity,
            String description,
            String imageUrl,
            Product.DietaryType dietaryType,
            int prepTimeMins,
            boolean isRapidReady,
            String customizationOptions
    ) {}

    public static final List<CatalogItem> CURATED_MENU = List.of(
            // Beverages
            new CatalogItem(
                    "Diet Coke (300ml Chilled Can)",
                    "Beverages",
                    new BigDecimal("40.00"),
                    50,
                    "Ice-cold zero-sugar Diet Coke 300ml can straight from the canteen chiller.",
                    "https://images.pexels.com/photos/50593/coca-cola-cold-drink-soft-drink-coke-50593.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 2, true, "Chilled Can:+0,Add Ice Cup:+5"
            ),
            new CatalogItem(
                    "Monster Energy Original (350ml Can)",
                    "Beverages",
                    new BigDecimal("125.00"),
                    30,
                    "Chilled 350ml Monster Energy original can for late-night study sessions and labs.",
                    "https://images.pexels.com/photos/1267697/pexels-photo-1267697.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 2, true, "Extra Chilled:+0"
            ),
            new CatalogItem(
                    "Chilled Cold Coffee with Vanilla Scoop",
                    "Beverages",
                    new BigDecimal("70.00"),
                    35,
                    "Classic campus cafe-style blended cold coffee topped with a creamy vanilla ice cream scoop.",
                    "https://images.pexels.com/photos/2615323/pexels-photo-2615323.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 5, true, "Extra Espresso Shot:+20,Chocolate Drizzle:+10,Less Sugar:+0"
            ),
            new CatalogItem(
                    "Fresh Lime Mint Cooler",
                    "Beverages",
                    new BigDecimal("35.00"),
                    45,
                    "Refreshing nimbu pani cooler muddled with fresh mint leaves and chilled soda.",
                    "https://images.pexels.com/photos/1232152/pexels-photo-1232152.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 3, true, "Sweet & Salty:+0,Masala Fizz:+5,Less Ice:+0"
            ),

            // Milkshakes
            new CatalogItem(
                    "Thick Belgian Chocolate Milkshake",
                    "Milkshakes",
                    new BigDecimal("80.00"),
                    25,
                    "Rich and creamy Belgian dark chocolate shake blended thick with chilled milk.",
                    "https://images.pexels.com/photos/3727250/pexels-photo-3727250.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 6, false, "Whipped Cream:+15,Choco Chips:+15"
            ),
            new CatalogItem(
                    "Oreo Crumble Thick Shake",
                    "Milkshakes",
                    new BigDecimal("85.00"),
                    25,
                    "Velvety vanilla-chocolate milkshake loaded with crushed Oreo cookie crumble.",
                    "https://images.pexels.com/photos/6412830/pexels-photo-6412830.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 6, false, "Extra Oreo Crumble:+15,Vanilla Scoop:+20"
            ),
            new CatalogItem(
                    "Alphonso Mango Cream Shake",
                    "Milkshakes",
                    new BigDecimal("80.00"),
                    20,
                    "Sweet Alphonso mango pulp blended with fresh cream and chilled milk.",
                    "https://images.pexels.com/photos/1346347/pexels-photo-1346347.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 6, false, "Mango Pulp Topping:+15,No Sugar Added:+0"
            ),

            // Bakery & Curry Puffs
            new CatalogItem(
                    "Crispy Egg Curry Puff",
                    "Bakery & Curry Puffs",
                    new BigDecimal("30.00"),
                    40,
                    "Flaky golden puff pastry stuffed with spiced masala boiled egg and caramelized onions.",
                    "https://images.pexels.com/photos/461060/pexels-photo-461060.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.EGG, 3, true, "Tomato Ketchup:+0,Mint Chutney:+5"
            ),
            new CatalogItem(
                    "Spiced Aloo & Peas Curry Puff",
                    "Bakery & Curry Puffs",
                    new BigDecimal("25.00"),
                    50,
                    "Freshly baked crispy veg puff filled with tempered potato, green peas, and garam masala.",
                    "https://images.pexels.com/photos/267308/pexels-photo-267308.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 3, true, "Tomato Ketchup:+0,Extra Cheese Slice:+15"
            ),
            new CatalogItem(
                    "Chicken Keema Masala Puff",
                    "Bakery & Curry Puffs",
                    new BigDecimal("35.00"),
                    30,
                    "Warm, flaky bakery puff packed with savory minced chicken keema and roasted spices.",
                    "https://images.pexels.com/photos/1775043/pexels-photo-1775043.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.NON_VEG, 4, true, "Garlic Mayo Dip:+15,Tomato Ketchup:+0"
            ),

            // Meals & Rice Bowls
            new CatalogItem(
                    "Chicken Tikka & Jeera Rice Bowl",
                    "Meals & Rice Bowls",
                    new BigDecimal("140.00"),
                    20,
                    "Char-grilled chicken tikka chunks served over fragrant jeera rice with mint-yogurt drizzle.",
                    "https://images.pexels.com/photos/1624487/pexels-photo-1624487.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.NON_VEG, 14, false, "Extra Chicken Tikka:+45,Boiled Egg:+15,Extra Raita:+10"
            ),
            new CatalogItem(
                    "Peri-Peri Popcorn Chicken Bowl",
                    "Meals & Rice Bowls",
                    new BigDecimal("150.00"),
                    20,
                    "Crunchy peri-peri spiced popcorn chicken served over seasoned rice with garlic mayo.",
                    "https://images.pexels.com/photos/2338407/pexels-photo-2338407.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.NON_VEG, 12, false, "Extra Cheese Sauce:+25,Peri-Peri Dip:+15,Spicy:+0"
            ),
            new CatalogItem(
                    "Paneer Tikka Masala Rice Bowl",
                    "Meals & Rice Bowls",
                    new BigDecimal("125.00"),
                    25,
                    "Smoky paneer tikka simmered in rich tomato makhani gravy over steamed basmati rice.",
                    "https://images.pexels.com/photos/2474661/pexels-photo-2474661.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 12, false, "Extra Paneer:+35,Butter Drizzle:+10,Medium Spice:+0"
            ),

            // Quick Snacks & Rolls
            new CatalogItem(
                    "Double Masala Street Maggi",
                    "Quick Snacks & Rolls",
                    new BigDecimal("45.00"),
                    60,
                    "Piping hot canteen-style Maggi noodles tossed with double masala, peas, and butter.",
                    "https://images.pexels.com/photos/884600/pexels-photo-884600.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 7, false, "Extra Cheese:+20,Fried Egg:+15,Extra Butter:+10"
            ),
            new CatalogItem(
                    "Punjabi Aloo Samosa (2 Pcs + Mint Chutney)",
                    "Quick Snacks & Rolls",
                    new BigDecimal("30.00"),
                    55,
                    "Two crisp golden samosas stuffed with spiced potato and coriander, served with mint chutney.",
                    "https://images.pexels.com/photos/4449068/pexels-photo-4449068.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 3, true, "Extra Mint Chutney:+5,Tamarind Chutney:+5"
            ),
            new CatalogItem(
                    "Double Chicken Shawarma Roll",
                    "Quick Snacks & Rolls",
                    new BigDecimal("110.00"),
                    25,
                    "Soft rumali wrap loaded with juicy roasted shawarma chicken, pickled veggies, and toum.",
                    "https://images.pexels.com/photos/461198/pexels-photo-461198.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.NON_VEG, 10, false, "Extra Toum Garlic Sauce:+15,Jalapenos:+10,No Pickles:+0"
            ),
            new CatalogItem(
                    "Crispy Peri-Peri French Fries",
                    "Quick Snacks & Rolls",
                    new BigDecimal("60.00"),
                    45,
                    "Golden crispy shoestring fries dusted generously with tangy peri-peri seasoning.",
                    "https://images.pexels.com/photos/1583884/pexels-photo-1583884.jpeg?auto=compress&cs=tinysrgb&w=800",
                    Product.DietaryType.VEG, 5, true, "Liquid Cheese Dip:+20,Peri-Peri Mayo:+15"
            )
    );

    @Override
    @Transactional
    public void run(String... args) {
        User canteenSeller = resolveOrCreateCanteenSeller();

        if (productRepository.count() == 0) {
            List<Product> products = CURATED_MENU.stream()
                    .map(item -> Product.builder()
                            .sellerId(canteenSeller.getUserId())
                            .productName(item.name())
                            .description(item.description())
                            .price(item.price())
                            .availableQuantity(item.quantity())
                            .category(item.category())
                            .imageUrl(item.imageUrl())
                            .dietaryType(item.dietaryType())
                            .prepTimeMins(item.prepTimeMins())
                            .isRapidReady(item.isRapidReady())
                            .customizationOptions(item.customizationOptions())
                            .productStatus(Product.ProductStatus.ACTIVE)
                            .build())
                    .toList();
            productRepository.saveAll(products);
            log.info("Seeded {} curated Indian college canteen products for seller {}",
                    products.size(), canteenSeller.getEmail());
        } else {
            Map<String, CatalogItem> byName = CURATED_MENU.stream()
                    .collect(Collectors.toMap(item -> item.name().toLowerCase(), Function.identity()));

            List<Product> existing = productRepository.findAll();
            int updated = 0;
            for (Product product : existing) {
                CatalogItem match = byName.get(product.getProductName().toLowerCase());
                if (match != null) {
                    boolean changed = false;
                    if (product.getImageUrl() == null || product.getImageUrl().isBlank()) {
                        product.setImageUrl(match.imageUrl());
                        changed = true;
                    }
                    if (product.getCustomizationOptions() == null || product.getCustomizationOptions().isBlank()) {
                        product.setDietaryType(match.dietaryType());
                        product.setPrepTimeMins(match.prepTimeMins());
                        product.setIsRapidReady(match.isRapidReady());
                        product.setCustomizationOptions(match.customizationOptions());
                        changed = true;
                    }
                    if (changed) {
                        updated++;
                    }
                }
            }
            if (updated > 0) {
                productRepository.saveAll(existing);
                log.info("Backfilled metadata/imageUrl on {} existing canteen products", updated);
            }
        }

        if (comboDealRepository.count() == 0) {
            List<Product> all = productRepository.findAll();
            Map<String, Product> map = all.stream()
                    .collect(Collectors.toMap(p -> p.getProductName().toLowerCase(), Function.identity(), (a, b) -> a));

            Product tikkaBowl = map.get("chicken tikka & jeera rice bowl");
            Product dietCoke = map.get("diet coke (300ml chilled can)");
            if (tikkaBowl != null && dietCoke != null) {
                comboDealRepository.save(ComboDeal.builder()
                        .sellerId(tikkaBowl.getSellerId())
                        .title("Tikka Bowl + Chilled Diet Coke Combo")
                        .description("Save ₹20 on our bestselling Chicken Tikka Rice Bowl with a 300ml Diet Coke.")
                        .primaryProductId(tikkaBowl.getProductId())
                        .secondaryProductId(dietCoke.getProductId())
                        .comboPrice(new BigDecimal("160.00"))
                        .isActive(true)
                        .build());
            }

            Product maggi = map.get("double masala street maggi");
            Product coffee = map.get("chilled cold coffee with vanilla scoop");
            if (maggi != null && coffee != null) {
                comboDealRepository.save(ComboDeal.builder()
                        .sellerId(maggi.getSellerId())
                        .title("Break-Time Maggi + Cold Coffee Combo")
                        .description("Save ₹15 on Double Masala Street Maggi paired with Chilled Cold Coffee.")
                        .primaryProductId(maggi.getProductId())
                        .secondaryProductId(coffee.getProductId())
                        .comboPrice(new BigDecimal("100.00"))
                        .isActive(true)
                        .build());
            }
        }
    }

    private User resolveOrCreateCanteenSeller() {
        return userRepository.findByEmail("canteen@campuseats.edu")
                .or(() -> userRepository.findByRole(User.Role.SELLER).stream().findFirst())
                .orElseGet(() -> userRepository.save(User.builder()
                        .fullName("Campus Canteen")
                        .email("canteen@campuseats.edu")
                        .passwordHash(passwordEncoder.encode("canteen123"))
                        .role(User.Role.SELLER)
                        .accountStatus(User.AccountStatus.ACTIVE)
                        .build()));
    }
}
