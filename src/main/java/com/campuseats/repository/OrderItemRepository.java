package com.campuseats.repository;

import com.campuseats.entity.OrderItem;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderItemRepository extends BaseOrderItemRepository {

    List<OrderItem> findBySubOrderIdOrderByOrderItemIdAsc(Long subOrderId);

    List<OrderItem> findByOrderIdOrderByOrderItemIdAsc(Long orderId);
}
