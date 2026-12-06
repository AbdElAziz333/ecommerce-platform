package com.aziz.gateway.service;

import static com.aziz.gateway.TestData.address;
import static com.aziz.gateway.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.List;
import java.util.Optional;

import com.aziz.gateway.dto.request.CreateAddressRequest;
import com.aziz.gateway.dto.request.UpdateAddressRequest;
import com.aziz.gateway.dto.response.AddressDto;
import com.aziz.gateway.model.Address;
import com.aziz.gateway.model.User;
import com.aziz.gateway.repository.AddressRepository;
import com.aziz.gateway.repository.UserRepository;
import com.aziz.gateway.util.enums.City;
import com.aziz.gateway.util.exceptions.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {
    @Mock
    AddressRepository repository;

    @Mock
    UserRepository users;

    @InjectMocks
    AddressService service;

    User owner;

    @BeforeEach
    void setUp() {
        owner = user(1L, "john@example.com");
    }

    private static CreateAddressRequest create(boolean def) {
        return new CreateAddressRequest("12 Nile St", "Work", City.CAIRO, "Cairo", "11511", def);
    }

    private void stubSave() {
        when(users.getReferenceById(1L)).thenReturn(owner);
        when(repository.save(any(Address.class))).thenAnswer(inv -> {
            Address a = inv.getArgument(0);
            ReflectionTestUtils.setField(a, "id", 10L);
            return a;
        });
    }

    @Test
    void getAddresses_mapsToDtos() {
        when(repository.findAllByUserIdOrderByDefaultShippingDescCreatedAtAsc(1L))
                .thenReturn(List.of(address(1L, owner, "Home", true), address(2L, owner, "Work", false)));

        List<AddressDto> result = service.getAddresses(1L);

        assertThat(result).extracting(AddressDto::id).containsExactly(1L, 2L);
        assertThat(result.get(0).defaultShipping()).isTrue();
    }

    @Test
    void getAddressById_owned_returnsDto() {
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(address(5L, owner, "Home", true)));

        assertThat(service.getAddressById(1L, 5L).label()).isEqualTo("Home");
    }

    @Test
    void getAddressById_notOwnedOrMissing_throwsNotFound() {
        when(repository.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAddressById(1L, 9L))
                .isInstanceOf(ApiException.class)
                .hasMessage("Address not found: 9");
    }

    @Test
    void createAddress_first_isAlwaysDefault() {
        when(repository.countByUserId(1L)).thenReturn(0L);
        stubSave();

        AddressDto dto = service.createAddress(1L, create(false));

        assertThat(dto.id()).isEqualTo(10L);
        assertThat(dto.defaultShipping()).isTrue();
        verify(repository).clearDefaultShipping(1L);
    }

    @Test
    void createAddress_additionalNonDefault_leavesExistingDefault() {
        when(repository.countByUserId(1L)).thenReturn(1L);
        stubSave();

        AddressDto dto = service.createAddress(1L, create(false));

        assertThat(dto.defaultShipping()).isFalse();
        verify(repository, never()).clearDefaultShipping(any());
    }

    @Test
    void createAddress_additionalDefault_clearsPreviousDefault() {
        when(repository.countByUserId(1L)).thenReturn(3L);
        stubSave();

        AddressDto dto = service.createAddress(1L, create(true));

        assertThat(dto.defaultShipping()).isTrue();
        verify(repository).clearDefaultShipping(1L);
    }

    @Test
    void createAddress_atLimit_throwsBadRequest() {
        when(repository.countByUserId(1L)).thenReturn(10L);

        assertThatThrownBy(() -> service.createAddress(1L, create(false)))
                .isInstanceOf(ApiException.class)
                .hasMessage("Maximum of 10 addresses reached");

        verify(repository, never()).save(any());
    }

    @Test
    void createAddress_blankLabel_defaultsToHome() {
        when(repository.countByUserId(1L)).thenReturn(1L);
        stubSave();

        AddressDto dto = service.createAddress(1L,
                new CreateAddressRequest("12 Nile St", " ", City.TANTA, "Gharbia", "31511", false));

        assertThat(dto.label()).isEqualTo("Home");
    }

    @Test
    void updateAddress_patchesOnlyProvidedFields() {
        Address a = address(5L, owner, "Home", true);
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(a));

        AddressDto dto = service.updateAddress(1L, 5L,
                new UpdateAddressRequest(null, "Office", City.ALEXANDRIA, null, null, null));

        assertThat(dto.label()).isEqualTo("Office");
        assertThat(dto.city()).isEqualTo(City.ALEXANDRIA);
        assertThat(dto.streetLine()).isEqualTo("12 Nile St");
        assertThat(dto.defaultShipping()).isTrue();
        verify(repository, never()).clearOtherDefaults(any(), any());
    }

    @Test
    void updateAddress_defaultTrue_clearsOthersAndMarksDefault() {
        Address a = address(5L, owner, "Work", false);
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(a));

        AddressDto dto = service.updateAddress(1L, 5L, new UpdateAddressRequest(null, null, null, null, null, true));

        assertThat(dto.defaultShipping()).isTrue();
        verify(repository).clearOtherDefaults(1L, 5L);
    }

    @Test
    void updateAddress_defaultFalse_doesNotUnsetDefault() {
        Address a = address(5L, owner, "Home", true);
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(a));

        AddressDto dto = service.updateAddress(1L, 5L, new UpdateAddressRequest(null, null, null, null, null, false));

        assertThat(dto.defaultShipping()).isTrue();
        verify(repository, never()).clearOtherDefaults(any(), any());
    }

    @Test
    void updateAddress_notFound_throws() {
        when(repository.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateAddress(1L, 9L, new UpdateAddressRequest(null, null, null, null, null, null)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void deleteAddress_default_promotesOldestRemaining() {
        Address deleted = address(5L, owner, "Home", true);
        Address next = address(6L, owner, "Work", false);
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(deleted));
        when(repository.findFirstByUserIdAndIdNotOrderByCreatedAtAsc(1L, 5L)).thenReturn(Optional.of(next));

        service.deleteAddress(1L, 5L);

        verify(repository).delete(deleted);
        assertThat(next.getDefaultShipping()).isTrue();
    }

    @Test
    void deleteAddress_defaultWithNoOthers_justDeletes() {
        Address deleted = address(5L, owner, "Home", true);
        when(repository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(deleted));
        when(repository.findFirstByUserIdAndIdNotOrderByCreatedAtAsc(1L, 5L)).thenReturn(Optional.empty());

        service.deleteAddress(1L, 5L);

        verify(repository).delete(deleted);
    }

    @Test
    void deleteAddress_nonDefault_doesNotTouchOthers() {
        Address deleted = address(6L, owner, "Work", false);
        when(repository.findByIdAndUserId(6L, 1L)).thenReturn(Optional.of(deleted));

        service.deleteAddress(1L, 6L);

        verify(repository).delete(deleted);
        verify(repository, never()).findFirstByUserIdAndIdNotOrderByCreatedAtAsc(any(), any());
    }

    @Test
    void deleteAddress_notFound_throws() {
        when(repository.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteAddress(1L, 9L)).isInstanceOf(ApiException.class);
        verify(repository, never()).delete(any());
    }
}
