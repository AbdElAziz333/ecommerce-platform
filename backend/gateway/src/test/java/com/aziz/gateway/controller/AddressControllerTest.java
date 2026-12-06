package com.aziz.gateway.controller;

import static com.aziz.gateway.Auth.asUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.aziz.gateway.config.SecurityConfig;
import com.aziz.gateway.dto.request.CreateAddressRequest;
import com.aziz.gateway.dto.request.UpdateAddressRequest;
import com.aziz.gateway.dto.response.AddressDto;
import com.aziz.gateway.service.AddressService;
import com.aziz.gateway.service.AuthCookieService;
import com.aziz.gateway.service.JwtService;
import com.aziz.gateway.util.enums.City;
import com.aziz.gateway.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AddressController.class)
@Import({SecurityConfig.class, AuthCookieService.class})
@ActiveProfiles("test")
class AddressControllerTest {
    private static final String URL = "/api/v1/addresses";
    private static final AddressDto ADDRESS =
            new AddressDto(5L, "Home", "12 Nile St", City.CAIRO, "Cairo", "11511", true);
    private static final String VALID_CREATE = """
            {"streetLine":"12 Nile St","label":"Home","city":"CAIRO","state":"Cairo",
             "postalCode":"11511","defaultShipping":true}""";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AddressService service;

    @MockitoBean
    JwtService jwtService;

    @Test
    void endpoints_requireAuthentication() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL + "/5")).andExpect(status().isUnauthorized());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE)).andExpect(status().isUnauthorized());
        mvc.perform(patch(URL + "/5").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete(URL + "/5")).andExpect(status().isUnauthorized());
    }

    @Test
    void getAddresses_returnsListForCurrentUser() throws Exception {
        when(service.getAddresses(1L)).thenReturn(List.of(ADDRESS));

        mvc.perform(get(URL).with(asUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].label").value("Home"))
                .andExpect(jsonPath("$.data[0].city").value("CAIRO"))
                .andExpect(jsonPath("$.data[0].defaultShipping").value(true));
    }

    @Test
    void getAddressById_returnsAddress() throws Exception {
        when(service.getAddressById(1L, 5L)).thenReturn(ADDRESS);

        mvc.perform(get(URL + "/5").with(asUser(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5));
    }

    @Test
    void getAddressById_notFound_returns404() throws Exception {
        when(service.getAddressById(1L, 9L)).thenThrow(ApiException.notFound("Address not found: 9"));

        mvc.perform(get(URL + "/9").with(asUser(1L))).andExpect(status().isNotFound());
    }

    @Test
    void createAddress_returns201() throws Exception {
        when(service.createAddress(eq(1L), any())).thenReturn(ADDRESS);

        mvc.perform(post(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(5));

        ArgumentCaptor<CreateAddressRequest> captor = ArgumentCaptor.forClass(CreateAddressRequest.class);
        verify(service).createAddress(eq(1L), captor.capture());
        assertThat(captor.getValue().city()).isEqualTo(City.CAIRO);
        assertThat(captor.getValue().defaultShipping()).isTrue();
    }

    @Test
    void createAddress_missingLabel_defaultsToHome() throws Exception {
        when(service.createAddress(eq(1L), any())).thenReturn(ADDRESS);

        mvc.perform(post(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"streetLine\":\"x\",\"city\":\"TANTA\",\"state\":\"Gharbia\",\"postalCode\":\"1\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<CreateAddressRequest> captor = ArgumentCaptor.forClass(CreateAddressRequest.class);
        verify(service).createAddress(eq(1L), captor.capture());
        assertThat(captor.getValue().label()).isEqualTo("Home");
        assertThat(captor.getValue().defaultShipping()).isFalse();
    }

    @Test
    void createAddress_invalidBodies_return400() throws Exception {
        String[] invalid = {
                "{}",
                "{\"streetLine\":\"\",\"city\":\"CAIRO\",\"state\":\"Cairo\",\"postalCode\":\"1\"}",
                "{\"streetLine\":\"x\",\"state\":\"Cairo\",\"postalCode\":\"1\"}", // no city
                "{\"streetLine\":\"x\",\"city\":\"MARS\",\"state\":\"Cairo\",\"postalCode\":\"1\"}", // unknown city
                "{\"streetLine\":\"x\",\"city\":\"CAIRO\",\"state\":\"\",\"postalCode\":\"1\"}",
                "{\"streetLine\":\"x\",\"city\":\"CAIRO\",\"state\":\"Cairo\",\"postalCode\":\"" + "9".repeat(21) + "\"}"
        };

        for (String body : invalid) {
            mvc.perform(post(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        verify(service, never()).createAddress(any(), any());
    }

    @Test
    void createAddress_limitReached_returns400() throws Exception {
        when(service.createAddress(eq(1L), any())).thenThrow(ApiException.badRequest("Maximum of 10 addresses reached"));

        mvc.perform(post(URL).with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content(VALID_CREATE))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateAddress_partialBody_isAccepted() throws Exception {
        when(service.updateAddress(eq(1L), eq(5L), any())).thenReturn(ADDRESS);

        mvc.perform(patch(URL + "/5").with(asUser(1L)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"Office\",\"defaultShipping\":true}"))
                .andExpect(status().isOk());

        ArgumentCaptor<UpdateAddressRequest> captor = ArgumentCaptor.forClass(UpdateAddressRequest.class);
        verify(service).updateAddress(eq(1L), eq(5L), captor.capture());
        assertThat(captor.getValue().label()).isEqualTo("Office");
        assertThat(captor.getValue().streetLine()).isNull();
        assertThat(captor.getValue().defaultShipping()).isTrue();
    }

    @Test
    void updateAddress_blankFieldsOrUnknownCity_return400() throws Exception {
        String[] invalid = {"{\"streetLine\":\" \"}", "{\"label\":\"\"}", "{\"state\":\"  \"}",
                "{\"postalCode\":\"\"}", "{\"city\":\"MARS\"}"};

        for (String body : invalid) {
            mvc.perform(patch(URL + "/5").with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        verify(service, never()).updateAddress(any(), any(), any());
    }

    @Test
    void updateAddress_notFound_returns404() throws Exception {
        when(service.updateAddress(eq(1L), eq(9L), any())).thenThrow(ApiException.notFound("Address not found: 9"));

        mvc.perform(patch(URL + "/9").with(asUser(1L)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteAddress_returns204() throws Exception {
        mvc.perform(delete(URL + "/5").with(asUser(1L))).andExpect(status().isNoContent());

        verify(service).deleteAddress(1L, 5L);
    }

    @Test
    void deleteAddress_notFound_returns404() throws Exception {
        org.mockito.Mockito.doThrow(ApiException.notFound("Address not found: 9"))
                .when(service).deleteAddress(1L, 9L);

        mvc.perform(delete(URL + "/9").with(asUser(1L))).andExpect(status().isNotFound());
    }
}
