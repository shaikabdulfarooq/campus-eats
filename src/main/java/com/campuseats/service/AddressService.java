package com.campuseats.service;

import com.campuseats.dto.AddressDTO;
import com.campuseats.dto.AddressRequest;
import com.campuseats.entity.Address;
import com.campuseats.entity.User;
import com.campuseats.exception.ResourceNotFoundException;
import com.campuseats.exception.UnauthorizedAccessException;
import com.campuseats.repository.AddressRepository;
import com.campuseats.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;

    public List<AddressDTO> listAddresses(Long buyerId) {
        requireBuyer(buyerId);
        return addressRepository.findByBuyerIdOrderByIsDefaultDescCreatedAtAsc(buyerId).stream()
                .map(this::toDto).collect(Collectors.toList());
    }

    public AddressDTO getAddress(Long buyerId, Long addressId) {
        requireBuyer(buyerId);
        Address address = addressRepository.findByBuyerIdAndAddressId(buyerId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address " + addressId + " not found"));
        return toDto(address);
    }

    @Transactional
    public AddressDTO addAddress(Long buyerId, AddressRequest request) {
        requireBuyer(buyerId);
        Address address = Address.builder()
                .buyerId(buyerId)
                .fullAddress(request.getFullAddress())
                .city(request.getCity())
                .state(request.getState())
                .postalCode(request.getPostalCode())
                .isDefault(request.getIsDefault() != null && request.getIsDefault())
                .build();
        if (Boolean.TRUE.equals(address.getIsDefault())) {
            addressRepository.findByBuyerIdOrderByIsDefaultDescCreatedAtAsc(buyerId).stream()
                    .filter(Address::getIsDefault)
                    .forEach(a -> a.setIsDefault(false));
        }
        return toDto(addressRepository.save(address));
    }

    @Transactional
    public AddressDTO updateAddress(Long buyerId, Long addressId, AddressRequest request) {
        requireBuyer(buyerId);
        Address address = addressRepository.findByBuyerIdAndAddressId(buyerId, addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Address " + addressId + " not found"));
        address.setFullAddress(request.getFullAddress());
        address.setCity(request.getCity());
        address.setState(request.getState());
        address.setPostalCode(request.getPostalCode());
        if (request.getIsDefault() != null) {
            address.setIsDefault(request.getIsDefault());
            if (Boolean.TRUE.equals(address.getIsDefault())) {
                addressRepository.findByBuyerIdOrderByIsDefaultDescCreatedAtAsc(buyerId).stream()
                        .filter(a -> !a.getAddressId().equals(addressId))
                        .filter(Address::getIsDefault)
                        .forEach(a -> a.setIsDefault(false));
            }
        }
        return toDto(addressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long buyerId, Long addressId) {
        requireBuyer(buyerId);
        if (!addressRepository.findByBuyerIdAndAddressId(buyerId, addressId).isPresent()) {
            throw new ResourceNotFoundException("Address " + addressId + " not found");
        }
        addressRepository.deleteById(addressId);
    }

    private AddressDTO toDto(Address a) {
        AddressDTO dto = new AddressDTO();
        dto.setAddressId(a.getAddressId());
        dto.setFullAddress(a.getFullAddress());
        dto.setCity(a.getCity());
        dto.setState(a.getState());
        dto.setPostalCode(a.getPostalCode());
        dto.setIsDefault(a.getIsDefault());
        return dto;
    }

    private void requireBuyer(Long buyerId) {
        User user = userRepository.findById(buyerId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + buyerId + " not found"));
        if (user.getRole() != User.Role.BUYER) {
            throw new UnauthorizedAccessException("User " + buyerId + " is not a buyer.");
        }
    }
}
