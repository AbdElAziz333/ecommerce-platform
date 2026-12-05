package com.aziz.gateway.dto.response;

import com.aziz.gateway.model.Address;
import com.aziz.gateway.util.enums.City;

public record AddressDto(Long id, String label, String streetLine, City city,
                         String state, String postalCode, boolean defaultShipping) {
    public static AddressDto from(Address a) {
        return new AddressDto(a.getId(), a.getLabel(), a.getStreetLine(), a.getCity(),
                a.getState(), a.getPostalCode(), a.getDefaultShipping()); //TODO: gotta be isDefaultShipping
    }
}