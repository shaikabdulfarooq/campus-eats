package com.campuseats;

import com.campuseats.config.CanteenCatalogSeeder;
import com.campuseats.entity.Product;
import com.campuseats.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CanteenCatalogSeederIntegrationTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CanteenCatalogSeeder seeder;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void seederPopulatesCuratedCanteenMenuAndIsIdempotent() {
        List<Product> seeded = productRepository.findAll();
        assertThat(seeded.size()).isGreaterThanOrEqualTo(CanteenCatalogSeeder.CURATED_MENU.size());

        for (CanteenCatalogSeeder.CatalogItem item : CanteenCatalogSeeder.CURATED_MENU) {
            Product match = seeded.stream()
                    .filter(p -> p.getProductName().equals(item.name()))
                    .findFirst()
                    .orElseThrow();
            assertThat(match.getImageUrl()).isEqualTo(item.imageUrl());
            assertThat(match.getCategory()).isEqualTo(item.category());
            assertThat(match.getPrice()).isEqualByComparingTo(item.price());
        }

        // Blank out one imageUrl and re-run seeder; it should backfill without duplicating
        int countBefore = productRepository.findAll().size();
        Product first = seeded.get(0);
        String originalUrl = first.getImageUrl();
        first.setImageUrl(null);
        productRepository.save(first);

        seeder.run();

        assertThat(productRepository.findAll().size()).isEqualTo(countBefore);
        Product reloaded = productRepository.findById(first.getProductId()).orElseThrow();
        assertThat(reloaded.getImageUrl()).isEqualTo(originalUrl);
    }

    @Test
    void productsPageRendersCuratedImagesAndFallbackSvg() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aspect-[4/3]")))
                .andExpect(content().string(containsString("/images/placeholder-food.svg")))
                .andExpect(content().string(containsString("images.pexels.com/photos/")));

        mockMvc.perform(get("/images/placeholder-food.svg"))
                .andExpect(status().isOk());
    }
}
