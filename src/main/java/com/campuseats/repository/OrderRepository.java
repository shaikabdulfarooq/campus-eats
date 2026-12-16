package com.campuseats.repository;

import com.campuseats.entity.Order;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends BaseOrderRepository {

    List<Order> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);

    Optional<Order> findByOrderNumber(String orderNumber);

    Optional<Order> findByOrderIdAndBuyerId(Long orderId, Long buyerId);

    Optional<Order> findByPickupToken(String pickupToken);

    Optional<Order> findByPickupOtp(String pickupOtp);

    boolean existsByOrderNumber(String orderNumber);
}
