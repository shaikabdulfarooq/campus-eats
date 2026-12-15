package com.campuseats.repository;

import com.campuseats.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link Product}. Concrete {@link ProductRepository} adds
 * custom queries; the base keeps the JpaRepository contract free of extra
 * imports to work around a javac 25 classpath-lookup quirk.
 */
public interface BaseProductRepository extends JpaRepository<Product, Long> {
}
