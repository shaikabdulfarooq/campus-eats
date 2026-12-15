package com.campuseats.repository;

import com.campuseats.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link OrderItem}; see {@link BaseUserRepository} note.
 */
public interface BaseOrderItemRepository extends JpaRepository<OrderItem, Long> {
}
