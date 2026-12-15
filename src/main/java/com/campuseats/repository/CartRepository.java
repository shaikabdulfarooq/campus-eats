package com.campuseats.repository;

import com.campuseats.entity.Cart;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CartRepository extends BaseCartRepository {

    Optional<Cart> findByBuyerId(Long buyerId);
}
