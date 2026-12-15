package com.campuseats.repository;

import com.campuseats.entity.Address;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AddressRepository extends BaseAddressRepository {

    List<Address> findByBuyerIdOrderByIsDefaultDescCreatedAtAsc(Long buyerId);

    Optional<Address> findByBuyerIdAndAddressId(Long buyerId, Long addressId);
}
