package com.campuseats.repository;

import com.campuseats.entity.Cart;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link Cart}; see {@link BaseUserRepository} note.
 */
public interface BaseCartRepository extends JpaRepository<Cart, Long> {
}
