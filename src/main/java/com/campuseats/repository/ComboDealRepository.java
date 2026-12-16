package com.campuseats.repository;

import com.campuseats.entity.ComboDeal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComboDealRepository extends JpaRepository<ComboDeal, Long> {

    List<ComboDeal> findByIsActiveTrueOrderByCreatedAtDesc();

    List<ComboDeal> findBySellerIdOrderByCreatedAtDesc(Long sellerId);
}
