package com.campuseats.repository;

import com.campuseats.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link CartItem}; see {@link BaseUserRepository} note.
 */
public interface BaseCartItemRepository extends JpaRepository<CartItem, Long> {
}
