package com.campuseats.repository;

import com.campuseats.entity.Payment;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends BasePaymentRepository {

    Optional<Payment> findByOrderId(Long orderId);
}
