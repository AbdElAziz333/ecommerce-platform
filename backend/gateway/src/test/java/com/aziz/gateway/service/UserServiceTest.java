package com.aziz.gateway.service;

import static com.aziz.gateway.TestData.admin;
import static com.aziz.gateway.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.aziz.gateway.dto.request.UpdatePasswordRequest;
import com.aziz.gateway.dto.request.UpdateUserRequest;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.model.User;
import com.aziz.gateway.repository.RefreshTokenRepository;
import com.aziz.gateway.repository.UserRepository;
import com.aziz.gateway.util.enums.Language;
import com.aziz.gateway.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    UserRepository repository;

    @Mock
    PasswordEncoder encoder;

    @Mock
    RefreshTokenRepository refreshTokens;

    @InjectMocks
    UserService service;

    @Test
    void getUser_returnsDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(user(1L, "john@example.com")));

        UserDto dto = service.getUser(1L);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.email()).isEqualTo("john@example.com");
        assertThat(dto.preferredLanguage()).isEqualTo(Language.ARABIC);
    }

    @Test
    void getUser_unknown_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getUser(99L))
                .isInstanceOf(ApiException.class)
                .hasMessage("User not found: 99");
    }

    @Test
    void updateUser_appliesOnlyProvidedFields() {
        User u = user(1L, "john@example.com");
        when(repository.findById(1L)).thenReturn(Optional.of(u));

        UserDto dto = service.updateUser(1L, new UpdateUserRequest("Jane", null, null, Language.ENGLISH));

        assertThat(dto.firstName()).isEqualTo("Jane");
        assertThat(dto.lastName()).isEqualTo("Doe");
        assertThat(dto.phoneNumber()).isEqualTo("01012345678");
        assertThat(dto.preferredLanguage()).isEqualTo(Language.ENGLISH);
    }

    @Test
    void updateUser_unknown_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateUser(99L, new UpdateUserRequest(null, null, null, null)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void changePassword_success_hashesNewPasswordAndRevokesAllRefreshTokens() {
        User u = user(1L, "john@example.com");
        when(repository.findById(1L)).thenReturn(Optional.of(u));
        when(encoder.matches("old-password", "hash")).thenReturn(true);
        when(encoder.matches("new-password", "hash")).thenReturn(false);
        when(encoder.encode("new-password")).thenReturn("new-hash");

        service.changePassword(1L, new UpdatePasswordRequest("old-password", "new-password"));

        assertThat(u.getPassword()).isEqualTo("new-hash");
        verify(refreshTokens).deleteAllForUser(1L);
    }

    @Test
    void changePassword_wrongCurrentPassword_throwsBadRequest() {
        User u = user(1L, "john@example.com");
        when(repository.findById(1L)).thenReturn(Optional.of(u));
        when(encoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(1L, new UpdatePasswordRequest("wrong", "new-password")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Current password is incorrect");

        assertThat(u.getPassword()).isEqualTo("hash");
        verifyNoInteractions(refreshTokens);
    }

    @Test
    void changePassword_sameAsCurrent_throwsBadRequest() {
        User u = user(1L, "john@example.com");
        when(repository.findById(1L)).thenReturn(Optional.of(u));
        when(encoder.matches("same-password", "hash")).thenReturn(true);

        assertThatThrownBy(() -> service.changePassword(1L, new UpdatePasswordRequest("same-password", "same-password")))
                .isInstanceOf(ApiException.class)
                .hasMessage("New password must be different from the current one");

        verify(encoder, never()).encode(anyString());
        verifyNoInteractions(refreshTokens);
    }

    @Test
    void deleteUser_removesUserAndRefreshTokens() {
        User u = user(1L, "john@example.com");
        when(repository.findById(1L)).thenReturn(Optional.of(u));

        service.deleteUser(1L);

        verify(repository).delete(u);
        verify(refreshTokens).deleteAllForUser(1L);
    }

    @Test
    void deleteUser_admin_isRejected() {
        when(repository.findById(1L)).thenReturn(Optional.of(admin(1L, "admin@example.com")));

        assertThatThrownBy(() -> service.deleteUser(1L))
                .isInstanceOf(ApiException.class)
                .hasMessage("The admin account cannot be deleted");

        verify(repository, never()).delete(org.mockito.ArgumentMatchers.any());
        verifyNoInteractions(refreshTokens);
    }

    @Test
    void deleteUser_unknown_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteUser(99L)).isInstanceOf(ApiException.class);
    }
}
