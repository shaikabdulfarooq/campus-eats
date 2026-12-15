package com.campuseats.repository;

import com.campuseats.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link Payment}; see {@link BaseUserRepository} note.
 */
public interface BasePaymentRepository extends JpaRepository<Payment, Long> {
}
