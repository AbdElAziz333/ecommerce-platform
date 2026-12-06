package com.aziz.gateway.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.aziz.gateway.config.JwtProperties;
import com.aziz.gateway.config.JwtProperties.Token;
import com.aziz.gateway.dto.response.AuthTokens;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class AuthCookieServiceTest {
    private static AuthCookieService service(boolean secured) {
        return new AuthCookieService(new JwtProperties("test-secret-test-secret-test-secret-1234",
                new Token("access_token", Duration.ofMinutes(15), secured),
                new Token("refresh_token", Duration.ofDays(7), secured)));
    }

    private static String cookie(HttpHeaders headers, String name) {
        return headers.get(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith(name + "="))
                .findFirst().orElseThrow();
    }

    @Test
    void authHeaders_setsBothCookiesWithExpectedAttributes() {
        HttpHeaders headers = service(false).authHeaders(new AuthTokens("acc", "ref"));

        assertThat(headers.get(HttpHeaders.SET_COOKIE)).hasSize(2);
        assertThat(cookie(headers, "access_token"))
                .startsWith("access_token=acc")
                .contains("Path=/", "Max-Age=900", "HttpOnly", "SameSite=Lax")
                .doesNotContain("Secure");
        assertThat(cookie(headers, "refresh_token"))
                .startsWith("refresh_token=ref")
                .contains("Path=/api/v1/auth", "Max-Age=604800", "HttpOnly", "SameSite=Strict");
    }

    @Test
    void authHeaders_addsSecureFlagWhenConfigured() {
        HttpHeaders headers = service(true).authHeaders(new AuthTokens("acc", "ref"));

        assertThat(cookie(headers, "access_token")).contains("Secure");
        assertThat(cookie(headers, "refresh_token")).contains("Secure");
    }

    @Test
    void signedIn_returnsNoContentWithCookies() {
        ResponseEntity<Void> response = service(false).signedIn(new AuthTokens("acc", "ref"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(2);
    }

    @Test
    void signedOut_expiresBothCookies() {
        ResponseEntity<Void> response = service(false).signedOut();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(cookie(response.getHeaders(), "access_token")).startsWith("access_token=;").contains("Max-Age=0");
        assertThat(cookie(response.getHeaders(), "refresh_token")).startsWith("refresh_token=;").contains("Max-Age=0");
    }

    @Test
    void readTokens_returnsCookieValuesOrNull() {
        AuthCookieService service = service(false);
        MockHttpServletRequest withCookies = new MockHttpServletRequest();
        withCookies.setCookies(new Cookie("access_token", "acc"), new Cookie("refresh_token", "ref"));

        assertThat(service.readAccessToken(withCookies)).isEqualTo("acc");
        assertThat(service.readRefreshToken(withCookies)).isEqualTo("ref");
        assertThat(service.readAccessToken(new MockHttpServletRequest())).isNull();
        assertThat(service.readRefreshToken(new MockHttpServletRequest())).isNull();
    }
}
