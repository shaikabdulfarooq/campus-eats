package com.campuseats.repository;

import com.campuseats.entity.PickupSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PickupSlotRepository extends JpaRepository<PickupSlot, Long> {

    List<PickupSlot> findBySlotDateOrderByIsAsapDescStartTimeAsc(LocalDate slotDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PickupSlot s WHERE s.slotId = :id")
    Optional<PickupSlot> findByIdForUpdate(@Param("id") Long id);
}
