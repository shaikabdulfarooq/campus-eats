package com.campuseats.repository;

import com.campuseats.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link Order}; see {@link BaseUserRepository} note.
 */
public interface BaseOrderRepository extends JpaRepository<Order, Long> {
}
