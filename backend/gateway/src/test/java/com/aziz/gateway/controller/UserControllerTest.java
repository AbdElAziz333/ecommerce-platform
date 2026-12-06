package com.aziz.gateway.controller;

import static com.aziz.gateway.Auth.asUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aziz.gateway.config.SecurityConfig;
import com.aziz.gateway.dto.request.UpdatePasswordRequest;
import com.aziz.gateway.dto.request.UpdateUserRequest;
import com.aziz.gateway.dto.response.AuthTokens;
import com.aziz.gateway.dto.response.UserDto;
import com.aziz.gateway.service.AuthCookieService;
import com.aziz.gateway.service.AuthService;
import com.aziz.gateway.service.JwtService;
import com.aziz.gateway.service.UserService;
import com.aziz.gateway.util.enums.Language;
import com.aziz.gateway.util.enums.Role;
import com.aziz.gateway.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, AuthCookieService.class})
@ActiveProfiles("test")
class UserControllerTest {
    private static final String URL = "/api/v1/users/current";
    private static final UserDto USER =
            new UserDto(1L, "John", "Doe", "john@example.com", "01012345678", Role.CUSTOMER, Language.ARABIC);

    @Autowired
    MockMvc mvc;

    @MockitoBean
    UserService userService;

    @MockitoBean
    AuthService authService;

    @MockitoBean
    JwtService jwtService;

    @Test
    void getCurrentUser_returnsProfileOfAuthenticatedUser() throws Exception {
        when(userService.getUser(1L)).thenReturn(USER);

        mvc.perform(get(URL).with(asUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("john@example.com"))
                .andExpect(jsonPath("$.data.preferredLanguage").value("ARABIC"));
    }

    @Test
    void endpoints_requireAuthentication() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(patch(URL).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(put(URL + "/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"a\",\"newPassword\":\"password123\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void getCurrentUser_notFound_returns404() throws Exception {
        when(userService.getUser(1L)).thenThrow(ApiException.notFound("User not found: 1"));

        mvc.perform(get(URL).with(asUser(1L))).andExpect(status().isNotFound());
    }

    @Test
    void updateCurrentUser_passesRequestToService() throws Exception {
        when(userService.updateUser(eq(1L), any())).thenReturn(
                new UserDto(1L, "Jane", "Doe", "john@example.com", "01012345678", Role.CUSTOMER, Language.ENGLISH));

        mvc.perform(patch(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Jane\",\"preferredLanguage\":\"ENGLISH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Jane"))
                .andExpect(jsonPath("$.data.preferredLanguage").value("ENGLISH"));

        ArgumentCaptor<UpdateUserRequest> captor = ArgumentCaptor.forClass(UpdateUserRequest.class);
        verify(userService).updateUser(eq(1L), captor.capture());
        assertThat(captor.getValue().firstName()).isEqualTo("Jane");
        assertThat(captor.getValue().lastName()).isNull();
    }

    @Test
    void updateCurrentUser_emptyBody_isAllowed() throws Exception {
        when(userService.updateUser(eq(1L), any())).thenReturn(USER);

        mvc.perform(patch(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void updateCurrentUser_invalidFields_return400() throws Exception {
        String[] invalid = {
                "{\"firstName\":\"  \"}",
                "{\"lastName\":\"\"}",
                "{\"phoneNumber\":\"abc\"}",
                "{\"preferredLanguage\":\"KLINGON\"}"
        };
        for (String body : invalid) {
            mvc.perform(patch(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(userService, never()).updateUser(any(), any());
    }

    @Test
    void updatePassword_changesPasswordAndReissuesCookies() throws Exception {
        when(authService.startSession(1L)).thenReturn(new AuthTokens("new-acc", "new-ref"));

        mvc.perform(put(URL + "/password").with(asUser(1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old-password\",\"newPassword\":\"new-password\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("access_token=new-acc"), containsString("refresh_token=new-ref"))));

        ArgumentCaptor<UpdatePasswordRequest> captor = ArgumentCaptor.forClass(UpdatePasswordRequest.class);
        verify(userService).changePassword(eq(1L), captor.capture());
        assertThat(captor.getValue()).isEqualTo(new UpdatePasswordRequest("old-password", "new-password"));
    }

    @Test
    void updatePassword_wrongCurrentPassword_returns400_andDoesNotStartSession() throws Exception {
        doThrow(ApiException.badRequest("Current password is incorrect")).when(userService).changePassword(eq(1L), any());

        mvc.perform(put(URL + "/password").with(asUser(1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"new-password\"}"))
                .andExpect(status().isBadRequest());

        verify(authService, never()).startSession(any());
    }

    @Test
    void updatePassword_tooShortNewPassword_returns400() throws Exception {
        mvc.perform(put(URL + "/password").with(asUser(1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old-password\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());

        verify(userService, never()).changePassword(any(), any());
    }

    @Test
    void deleteCurrentUser_returns204AndExpiresCookies() throws Exception {
        mvc.perform(delete(URL).with(asUser(1L)))
                .andExpect(status().isNoContent())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItems(containsString("access_token=;"), containsString("refresh_token=;"))));

        verify(userService).deleteUser(1L);
    }

    @Test
    void deleteCurrentUser_admin_returns400() throws Exception {
        doThrow(ApiException.badRequest("The admin account cannot be deleted")).when(userService).deleteUser(1L);

        mvc.perform(delete(URL).with(asUser(1L))).andExpect(status().isBadRequest());
    }
}
