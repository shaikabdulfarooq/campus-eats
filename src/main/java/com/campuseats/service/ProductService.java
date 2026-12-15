package com.campuseats.service;

import com.campuseats.dto.ProductDTO;
import com.campuseats.dto.ProductRequest;
import com.campuseats.entity.Product;
import com.campuseats.entity.User;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.ProductRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    public static final int LOW_STOCK_THRESHOLD = 5;

    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    @Transactional
    public ProductDTO createProduct(Long sellerId, ProductRequest request) {
        requireSeller(sellerId);
        Product product = Product.builder()
                .sellerId(sellerId)
                .productName(request.getProductName())
                .description(request.getDescription())
                .price(request.getPrice())
                .availableQuantity(request.getAvailableQuantity())
                .category(request.getCategory())
                .imageUrl(request.getImageUrl())
                .productStatus(request.getProductStatus() != null
                        ? request.getProductStatus() : Product.ProductStatus.ACTIVE)
                .build();
        if (product.getAvailableQuantity() == 0) {
            product.setProductStatus(Product.ProductStatus.OUT_OF_STOCK);
        }
        return ProductDTO.from(productRepository.save(product));
    }

    @Transactional
    public ProductDTO updateProduct(Long sellerId, Long productId, ProductRequest request) {
        Product product = productRepository.findByProductIdAndSellerId(productId, sellerId)
                .orElseThrow(() -> new UnauthorizedAccessException(
                        "Product " + productId + " does not belong to seller " + sellerId));
        product.setProductName(request.getProductName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setAvailableQuantity(request.getAvailableQuantity());
        product.setCategory(request.getCategory());
        product.setImageUrl(request.getImageUrl());
        product.setProductStatus(request.getProductStatus() != null ? request.getProductStatus()
                : (request.getAvailableQuantity() == 0
                        ? Product.ProductStatus.OUT_OF_STOCK : Product.ProductStatus.ACTIVE));
        return ProductDTO.from(productRepository.save(product));
    }

    @Transactional
    public void toggleProductStatus(Long sellerId, Long productId) {
        Product product = productRepository.findByProductIdAndSellerId(productId, sellerId)
                .orElseThrow(() -> new UnauthorizedAccessException(
                        "Product " + productId + " does not belong to seller " + sellerId));
        product.setProductStatus(product.getProductStatus() == Product.ProductStatus.ACTIVE
                ? Product.ProductStatus.INACTIVE : Product.ProductStatus.ACTIVE);
    }

    @Transactional
    public void deleteProduct(Long sellerId, Long productId) {
        if (!productRepository.existsByProductIdAndSellerId(productId, sellerId)) {
            throw new UnauthorizedAccessException("Product " + productId + " does not belong to seller " + sellerId);
        }
        productRepository.deleteById(productId);
    }

    public List<ProductDTO> getSellerProducts(Long sellerId) {
        return productRepository.findBySellerIdOrderByCreatedAtDesc(sellerId).stream()
                .map(ProductDTO::from).collect(Collectors.toList());
    }

    public List<ProductDTO> getSellerProductsByStatus(Long sellerId, Product.ProductStatus status) {
        return productRepository.findBySellerIdAndProductStatusOrderByCreatedAtDesc(sellerId, status).stream()
                .map(ProductDTO::from).collect(Collectors.toList());
    }

    public List<ProductDTO> getLowStockProducts(Long sellerId) {
        return productRepository.findBySellerIdOrderByCreatedAtDesc(sellerId).stream()
                .map(ProductDTO::from)
                .filter(dto -> dto.getAvailableQuantity() <= LOW_STOCK_THRESHOLD)
                .collect(Collectors.toList());
    }

    public ProductDTO getActiveProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product " + productId + " not found"));
        return ProductDTO.from(product);
    }

    public ProductDTO getSellerProduct(Long sellerId, Long productId) {
        Product product = productRepository.findByProductIdAndSellerId(productId, sellerId)
                .orElseThrow(() -> new UnauthorizedAccessException(
                        "Product " + productId + " does not belong to seller " + sellerId));
        return ProductDTO.from(product);
    }

    public List<String> listActiveCategories() {
        return productRepository.findByProductStatusOrderByCreatedAtDesc(Product.ProductStatus.ACTIVE).stream()
                .map(Product::getCategory)
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    public Page<ProductDTO> listActiveProducts(String keyword, String category, Pageable pageable) {
        List<Product> products = productRepository
                .findByProductStatusAndAvailableQuantityGreaterThan(Product.ProductStatus.ACTIVE, 0, pageable)
                .stream()
                .filter(p -> (keyword == null || keyword.isBlank()
                        || p.getProductName().toLowerCase().contains(keyword.toLowerCase()))
                        && (category == null || category.isBlank()
                        || category.equalsIgnoreCase(p.getCategory())))
                .toList();
        int start = (int) Math.min(pageable.getOffset(), products.size());
        int end = (int) Math.min(start + pageable.getPageSize(), products.size());
        List<ProductDTO> content = products.subList(start, end).stream()
                .map(ProductDTO::from).toList();
        return new org.springframework.data.domain.PageImpl<>(content, pageable, products.size());
    }

    private void requireSeller(Long sellerId) {
        User user = userRepository.findById(sellerId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + sellerId + " not found"));
        if (user.getRole() != User.Role.SELLER) {
            throw new UnauthorizedAccessException("User " + sellerId + " is not a seller.");
        }
    }
}
