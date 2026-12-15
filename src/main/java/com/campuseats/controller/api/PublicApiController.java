package com.campuseats.controller.api;

import com.campuseats.dto.ProductDTO;
import com.campuseats.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicApiController {

    private final ProductService productService;

    @GetMapping("/products")
    public Page<ProductDTO> listProducts(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) String category,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "12") int size) {
        return productService.listActiveProducts(q, category, PageRequest.of(Math.max(page, 0), Math.min(size, 100)));
    }

    @GetMapping("/products/{productId}")
    public ProductDTO getProduct(@PathVariable Long productId) {
        return productService.getActiveProduct(productId);
    }

    @GetMapping("/categories")
    public List<String> listCategories() {
        return productService.listActiveCategories();
    }
}
