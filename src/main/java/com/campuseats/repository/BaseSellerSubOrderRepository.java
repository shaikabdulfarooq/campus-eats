package com.campuseats.repository;

import com.campuseats.entity.SellerSubOrder;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link SellerSubOrder}; see {@link BaseUserRepository} note.
 */
public interface BaseSellerSubOrderRepository extends JpaRepository<SellerSubOrder, Long> {
}
