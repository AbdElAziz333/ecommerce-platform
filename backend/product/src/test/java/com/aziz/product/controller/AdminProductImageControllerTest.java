package com.aziz.product.controller;

import com.aziz.product.dto.response.ImageDto;
import com.aziz.product.service.ProductImageService;
import com.aziz.product.util.exceptions.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminProductImageController.class, properties = "storage.type=none")
class AdminProductImageControllerTest {

    static final String URL = "/api/v1/admin/products/1/images";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ProductImageService service;

    private static MockMultipartFile file() {
        return new MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3});
    }

    @Test
    void upload_returns201AndForwardsFileAndVariantId() throws Exception {
        when(service.upload(eq(1L), eq(5L), any())).thenReturn(new ImageDto(7L, 5L, "/media/a.png", 0, true));

        mvc.perform(multipart(URL).file(file()).param("variantId", "5"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.url").value("/media/a.png"));

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(service).upload(eq(1L), eq(5L), captor.capture());
        assertThat(captor.getValue().getBytes()).containsExactly(1, 2, 3);
    }

    @Test
    void upload_variantIdIsOptional() throws Exception {
        when(service.upload(eq(1L), eq(null), any())).thenReturn(new ImageDto(7L, null, "/media/a.png", 0, true));
        mvc.perform(multipart(URL).file(file())).andExpect(status().isCreated());
    }

    @Test
    void upload_badRequests() throws Exception {
        mvc.perform(multipart(URL).param("variantId", "5")).andExpect(status().isBadRequest());           // no file
        mvc.perform(multipart(URL).file(file()).param("variantId", "x")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void upload_serviceErrorsMapToStatusCodes() throws Exception {
        when(service.upload(any(), any(), any()))
                .thenThrow(ApiException.badRequest("Corrupt image"))
                .thenThrow(new MaxUploadSizeExceededException(5L * 1024 * 1024));

        mvc.perform(multipart(URL).file(file())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Corrupt image"));
        mvc.perform(multipart(URL).file(file())).andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.message").value("File is too large"));
    }

    @Test
    void setPrimaryAndDelete() throws Exception {
        when(service.setPrimary(1L, 7L)).thenReturn(new ImageDto(7L, null, "/media/a.png", 0, true));

        mvc.perform(patch(URL + "/7/primary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.primary").value(true));
        mvc.perform(delete(URL + "/7")).andExpect(status().isNoContent());
        verify(service).delete(1L, 7L);
    }
}