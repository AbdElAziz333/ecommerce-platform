package com.aziz.gateway.service;

import static com.aziz.gateway.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.aziz.gateway.dto.request.LoginRequest;
import com.aziz.gateway.dto.request.SignupRequest;
import com.aziz.gateway.dto.response.AuthSession;
import com.aziz.gateway.dto.response.AuthTokens;
import com.aziz.gateway.model.User;
import com.aziz.gateway.repository.RefreshTokenRepository;
import com.aziz.gateway.repository.UserRepository;
import com.aziz.gateway.util.enums.Role;
import com.aziz.gateway.util.exceptions.ApiException;
import io.jsonwebtoken.Claims;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    JwtService jwt;

    @Mock
    RefreshTokenRepository refreshTokens;

    @Mock
    UserRepository users;

    @Mock
    PasswordEncoder encoder;

    AuthService service;

    @BeforeEach
    void setUp() {
        when(encoder.encode("dummy-password")).thenReturn("dummy-hash");
        service = new AuthService(jwt, refreshTokens, users, encoder);
    }

    private void stubTokens() {
        when(jwt.generateRefreshToken(eq(1L), anyString())).thenReturn("refresh");
        when(jwt.generateAccessToken(1L, "ROLE_CUSTOMER")).thenReturn("access");
    }

    @Test
    void login_withValidCredentials_returnsSessionAndStoresRefreshToken() {
        User u = user(1L, "john@example.com");
        when(users.findByEmail("john@example.com")).thenReturn(Optional.of(u));
        when(encoder.matches("password123", "hash")).thenReturn(true);
        stubTokens();

        AuthSession session = service.login(new LoginRequest("john@example.com", "password123"));

        assertThat(session.user().id()).isEqualTo(1L);
        assertThat(session.tokens()).isEqualTo(new AuthTokens("access", "refresh"));
        verify(refreshTokens).save(eq(1L), anyString());
    }

    @Test
    void login_normalizesEmail() {
        User u = user(1L, "john@example.com");
        when(users.findByEmail("john@example.com")).thenReturn(Optional.of(u));
        when(encoder.matches("password123", "hash")).thenReturn(true);
        stubTokens();

        service.login(new LoginRequest("  JOHN@Example.COM ", "password123"));

        verify(users).findByEmail("john@example.com");
    }

    @Test
    void login_unknownEmail_stillChecksAgainstDummyHash_andFails() {
        when(users.findByEmail("ghost@example.com")).thenReturn(Optional.empty());
        when(encoder.matches("password123", "dummy-hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("ghost@example.com", "password123")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid email or password");

        verify(encoder).matches("password123", "dummy-hash");
        verifyNoInteractions(jwt, refreshTokens);
    }

    @Test
    void login_wrongPassword_failsWithSameMessage() {
        when(users.findByEmail("john@example.com")).thenReturn(Optional.of(user(1L, "john@example.com")));
        when(encoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("john@example.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid email or password");

        verifyNoInteractions(jwt, refreshTokens);
    }

    @Test
    void signup_createsCustomerWithHashedPasswordAndNormalizedEmail() {
        when(users.existsByEmail("john@example.com")).thenReturn(false);
        when(encoder.encode("password123")).thenReturn("hashed");
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });
        stubTokens();

        AuthSession session = service.signup(new SignupRequest("John", "Doe", " John@Example.com ",
                "password123", "01012345678"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("john@example.com");
        assertThat(captor.getValue().getPassword()).isEqualTo("hashed");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(session.user().id()).isEqualTo(1L);
        assertThat(session.tokens().accessToken()).isEqualTo("access");
        verify(refreshTokens).save(eq(1L), anyString());
    }

    @Test
    void signup_duplicateEmail_throwsConflict() {
        when(users.existsByEmail("john@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.signup(new SignupRequest("John", "Doe", "john@example.com",
                "password123", "01012345678")))
                .isInstanceOf(ApiException.class)
                .hasMessage("User already exists with provided email");

        verify(users, never()).save(any());
    }

    private Claims claims(String subject, String jti) {
        Claims c = mock(Claims.class);
        lenient().when(c.getSubject()).thenReturn(subject);
        lenient().when(c.getId()).thenReturn(jti);
        return c;
    }

    @Test
    void refreshToken_validAndUnused_rotatesTokens() {
        Claims parsed = claims("1", "jti-1");
        when(jwt.parseRefreshToken("rt")).thenReturn(Optional.of(parsed));
        when(refreshTokens.consume("jti-1")).thenReturn(Optional.of(1L));
        when(users.findById(1L)).thenReturn(Optional.of(user(1L, "john@example.com")));
        stubTokens();

        AuthTokens tokens = service.refreshToken("rt");

        assertThat(tokens).isEqualTo(new AuthTokens("access", "refresh"));
        verify(refreshTokens).consume("jti-1");
        verify(refreshTokens).save(eq(1L), anyString());
    }

    @Test
    void refreshToken_invalidJwt_throwsUnauthorized() {
        when(jwt.parseRefreshToken("bad")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refreshToken("bad"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid refresh token");

        verifyNoInteractions(refreshTokens, users);
    }

    @Test
    void refreshToken_alreadyUsedOrRevoked_throwsUnauthorized() {
        Claims parsed = claims("1", "jti-1");
        when(jwt.parseRefreshToken("rt")).thenReturn(Optional.of(parsed));
        when(refreshTokens.consume("jti-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refreshToken("rt"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid refresh token");

        verifyNoInteractions(users);
    }

    @Test
    void refreshToken_ownedByDifferentUser_throwsUnauthorized() {
        Claims parsed = claims("1", "jti-1");
        when(jwt.parseRefreshToken("rt")).thenReturn(Optional.of(parsed));
        when(refreshTokens.consume("jti-1")).thenReturn(Optional.of(2L));

        assertThatThrownBy(() -> service.refreshToken("rt"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Invalid refresh token");
    }

    @Test
    void startSession_unknownUser_throwsUnauthorized() {
        when(users.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.startSession(99L))
                .isInstanceOf(ApiException.class)
                .hasMessage("User no longer exists");
    }

    @Test
    void logout_validToken_consumesIt() {
        Claims parsed = claims("1", "jti-1");
        when(jwt.parseRefreshToken("rt")).thenReturn(Optional.of(parsed));

        service.logout("rt");

        verify(refreshTokens).consume("jti-1");
    }

    @Test
    void logout_invalidOrMissingToken_isNoOp() {
        when(jwt.parseRefreshToken(null)).thenReturn(Optional.empty());

        service.logout(null);

        verifyNoInteractions(refreshTokens);
    }
}
