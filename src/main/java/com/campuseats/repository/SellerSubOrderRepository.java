package com.campuseats.repository;

import com.campuseats.entity.SellerSubOrder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SellerSubOrderRepository extends BaseSellerSubOrderRepository {

    List<SellerSubOrder> findBySellerIdOrderByCreatedAtDesc(Long sellerId);

    List<SellerSubOrder> findBySellerIdAndSubOrderStatusOrderByCreatedAtDesc(Long sellerId,
                                                                           SellerSubOrder.SubOrderStatus status);

    List<SellerSubOrder> findByOrderIdOrderByCreatedAtAsc(Long orderId);

    Optional<SellerSubOrder> findBySubOrderIdAndSellerId(Long subOrderId, Long sellerId);

    Optional<SellerSubOrder> findById(Long subOrderId);
}
