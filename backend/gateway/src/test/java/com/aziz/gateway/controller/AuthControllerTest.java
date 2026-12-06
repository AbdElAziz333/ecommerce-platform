package com.aziz.gateway.controller;

import com.aziz.gateway.config.SecurityConfig;
import com.aziz.gateway.dto.response.AuthSession;
import com.aziz.gateway.dto.response.AuthTokens;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.service.AuthCookieService;
import com.aziz.gateway.service.AuthService;
import com.aziz.gateway.service.JwtService;
import com.aziz.gateway.util.enums.Language;
import com.aziz.gateway.util.enums.Role;
import com.aziz.gateway.util.exceptions.ApiException;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, AuthCookieService.class})
@ActiveProfiles("test")
class AuthControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuthService authService;

    @MockitoBean
    JwtService jwtService;

    private static final UserDto USER =
            new UserDto(1L, "John", "Doe", "john@example.com", "01012345678", Role.CUSTOMER, Language.ARABIC);
    private static final String SIGNUP = """
            {"firstName":"John","lastName":"Doe","email":"john@example.com",
             "password":"password123","phoneNumber":"01012345678"}""";

    @Test
    void login_returnsUserAndSetsAuthCookies() throws Exception {
        when(authService.login(any())).thenReturn(new AuthSession(USER, new AuthTokens("acc", "ref")));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"john@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.email").value("john@example.com"))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("access_token=acc"), containsString("refresh_token=ref"))));
    }

    @Test
    void login_invalidCredentials_returns400() throws Exception {
        when(authService.login(any())).thenThrow(ApiException.badRequest("Invalid email or password"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"john@example.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_invalidBody_returns400_andSkipsService() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(authService, never()).login(any());
    }

    @Test
    void signup_returns201WithCookies() throws Exception {
        when(authService.signup(any())).thenReturn(new AuthSession(USER, new AuthTokens("acc", "ref")));

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.firstName").value("John"))
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("access_token=acc"), containsString("refresh_token=ref"))));
    }

    @Test
    void signup_duplicateEmail_returns409() throws Exception {
        when(authService.signup(any())).thenThrow(ApiException.conflict("User already exists with provided email"));

        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP))
                .andExpect(status().isConflict());
    }

    @Test
    void signup_invalidFields_return400() throws Exception {
        String[] invalidBodies = {
                // short password
                "{\"firstName\":\"John\",\"lastName\":\"Doe\",\"email\":\"john@example.com\",\"password\":\"short\",\"phoneNumber\":\"01012345678\"}",
                // bad email
                "{\"firstName\":\"John\",\"lastName\":\"Doe\",\"email\":\"nope\",\"password\":\"password123\",\"phoneNumber\":\"01012345678\"}",
                // bad phone
                "{\"firstName\":\"John\",\"lastName\":\"Doe\",\"email\":\"john@example.com\",\"password\":\"password123\",\"phoneNumber\":\"123\"}",
                // blank first name
                "{\"firstName\":\" \",\"lastName\":\"Doe\",\"email\":\"john@example.com\",\"password\":\"password123\",\"phoneNumber\":\"01012345678\"}",
                // missing everything
                "{}"
        };

        for (String body : invalidBodies) {
            mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(authService, never()).signup(any());
    }

    @Test
    void refresh_withCookie_returns204AndRotatedCookies() throws Exception {
        when(authService.refreshToken("old-refresh")).thenReturn(new AuthTokens("new-acc", "new-ref"));

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", "old-refresh")))
                .andExpect(status().isNoContent())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("access_token=new-acc"), containsString("refresh_token=new-ref"))));
    }

    @Test
    void refresh_invalidToken_returns401() throws Exception {
        when(authService.refreshToken("bad")).thenThrow(ApiException.unauthorized("Invalid refresh token"));

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", "bad")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_withoutCookie_returns401() throws Exception {
        when(authService.refreshToken(null)).thenThrow(ApiException.unauthorized("Invalid refresh token"));

        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_revokesTokenAndExpiresCookies() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", "ref")))
                .andExpect(status().isNoContent())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("access_token=;"), containsString("refresh_token=;"))))
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("Max-Age=0"), containsString("Max-Age=0"))));

        verify(authService).logout("ref");
    }

    @Test
    void logout_withoutCookie_stillSucceeds() throws Exception {
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());

        verify(authService).logout(null);
    }
}
