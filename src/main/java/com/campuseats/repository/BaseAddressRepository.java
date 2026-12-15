package com.campuseats.repository;

import com.campuseats.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link Address}; see {@link BaseUserRepository} note.
 */
public interface BaseAddressRepository extends JpaRepository<Address, Long> {
}
