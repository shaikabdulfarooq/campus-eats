package com.campuseats.repository;

import com.campuseats.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends BaseProductRepository {

    List<Product> findBySellerIdOrderByCreatedAtDesc(Long sellerId);

    List<Product> findBySellerIdAndProductStatusOrderByCreatedAtDesc(Long sellerId, Product.ProductStatus productStatus);

    List<Product> findByProductStatusOrderByCreatedAtDesc(Product.ProductStatus productStatus);

    Page<Product> findByProductStatusAndAvailableQuantityGreaterThan(Product.ProductStatus productStatus,
                                                                    int quantity, Pageable pageable);

    List<Product> findByCategoryOrderByProductNameAsc(String category);

    List<Product> findByProductNameContainingIgnoreCase(String name);

    Optional<Product> findByProductIdAndSellerId(Long productId, Long sellerId);

    boolean existsByProductIdAndSellerId(Long productId, Long sellerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.productId = :id")
    Optional<Product> findByIdForUpdate(Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE Product p SET p.availableQuantity = p.availableQuantity - :qty, " +
           "p.productStatus = CASE WHEN (p.availableQuantity - :qty) = 0 " +
           "THEN com.campuseats.entity.Product.ProductStatus.OUT_OF_STOCK ELSE p.productStatus END " +
           "WHERE p.productId = :id AND p.availableQuantity >= :qty")
    int decrementStock(@Param("id") Long id, @Param("qty") int qty);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE Product p SET p.availableQuantity = p.availableQuantity + :qty, " +
           "p.productStatus = CASE WHEN p.productStatus = com.campuseats.entity.Product.ProductStatus.OUT_OF_STOCK " +
           "THEN com.campuseats.entity.Product.ProductStatus.ACTIVE ELSE p.productStatus END " +
           "WHERE p.productId = :id")
    int restoreStock(@Param("id") Long id, @Param("qty") int qty);
}
