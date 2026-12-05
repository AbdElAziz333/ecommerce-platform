package com.aziz.gateway.service;

import com.aziz.gateway.dto.request.CreateAddressRequest;
import com.aziz.gateway.dto.request.UpdateAddressRequest;
import com.aziz.gateway.dto.response.AddressDto;
import com.aziz.gateway.model.Address;
import com.aziz.gateway.repository.AddressRepository;
import com.aziz.gateway.repository.UserRepository;
import com.aziz.gateway.util.exceptions.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddressService {
    private static final int MAX_ADDRESSES = 10;

    private final AddressRepository repository;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public List<AddressDto> getAddresses(Long userId) {
        return repository.findAllByUserIdOrderByDefaultShippingDescCreatedAtAsc(userId)
                .stream().map(AddressDto::from).toList();
    }

    @Transactional(readOnly = true)
    public AddressDto getAddressById(Long userId, Long id) {
        return AddressDto.from(findOwned(userId, id));
    }

    @Transactional
    public AddressDto createAddress(Long userId, CreateAddressRequest r) {
        long count = repository.countByUserId(userId);
        if (count >= MAX_ADDRESSES) {
            throw ApiException.badRequest("Maximum of " + MAX_ADDRESSES + " addresses reached");
        }

        boolean makeDefault = r.defaultShipping() || count == 0;   // the first address is always the default
        if (makeDefault) repository.clearDefaultShipping(userId);

        Address address = repository.save(new Address(users.getReferenceById(userId), r.label(),
                r.streetLine(), r.city(), r.state(), r.postalCode(), makeDefault));

        log.info("Address {} created for user {}", address.getId(), userId);
        return AddressDto.from(address);
    }

    @Transactional
    public AddressDto updateAddress(Long userId, Long id, UpdateAddressRequest r) {
        Address address = findOwned(userId, id);
        address.update(r.label(), r.streetLine(), r.city(), r.state(), r.postalCode());

        // PATCH can only make an address the default; to change it, set another one to true
        if (Boolean.TRUE.equals(r.defaultShipping())) {
            repository.clearOtherDefaults(userId, id);
            address.markDefault();
        }

        return AddressDto.from(address);
    }

    @Transactional
    public void deleteAddress(Long userId, Long id) {
        Address address = findOwned(userId, id);
        repository.delete(address);

        if (address.getDefaultShipping()) {
            repository.findFirstByUserIdAndIdNotOrderByCreatedAtAsc(userId, id)
                    .ifPresent(Address::markDefault);
        }

        log.info("Address {} deleted for user {}", id, userId);
    }

    private Address findOwned(Long userId, Long id) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("Address not found: " + id));
    }
}