package com.aziz.gateway.service;

import com.aziz.gateway.config.JwtProperties;
import com.aziz.gateway.dto.response.AuthTokens;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class AuthCookieService {
    private final JwtProperties jwt;

    public HttpHeaders authHeaders(AuthTokens t) {
        return headers(accessCookie(t.accessToken(), jwt.accessToken().ttl()),
                refreshCookie(t.refreshToken(), jwt.refreshToken().ttl()));
    }

    public ResponseEntity<Void> signedIn(AuthTokens tokens) {
        return ResponseEntity.noContent().headers(authHeaders(tokens)).build();
    }

    public ResponseEntity<Void> signedOut() {
        return ResponseEntity.noContent()
                .headers(headers(accessCookie("", Duration.ZERO), refreshCookie("", Duration.ZERO)))
                .build();
    }

    public String readAccessToken(HttpServletRequest r)  {
        return read(r, jwt.accessToken().cookieName());
    }

    public String readRefreshToken(HttpServletRequest r) {
        return read(r, jwt.refreshToken().cookieName());
    }

    private ResponseCookie accessCookie(String value, Duration maxAge) {
        return cookie(jwt.accessToken(), value, maxAge, "Lax", "/");
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return cookie(jwt.refreshToken(), value, maxAge, "Strict", "/api/v1/auth");
    }

    private static ResponseCookie cookie(JwtProperties.Token t, String value, Duration maxAge,
                                         String sameSite, String path) {
        return ResponseCookie.from(t.cookieName(), value)
                .httpOnly(true).secure(t.secured())
                .sameSite(sameSite).path(path).maxAge(maxAge).build();
    }

    private static HttpHeaders headers(ResponseCookie... cookies) {
        HttpHeaders h = new HttpHeaders();
        for (ResponseCookie c : cookies) {
            h.add(HttpHeaders.SET_COOKIE, c.toString());
        }

        return h;
    }

    private static String read(HttpServletRequest request, String name) {
        Cookie c = WebUtils.getCookie(request, name);
        return c == null ? null : c.getValue();
    }
}