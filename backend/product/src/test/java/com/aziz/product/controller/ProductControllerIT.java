package com.aziz.product.controller;

import com.aziz.product.TestcontainersConfig;
import com.aziz.product.repository.ProductRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.aziz.product.TestData.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = {"eureka.client.enabled=false", "storage.local.path=build/test-uploads"})
class ProductControllerIT {

    static final String ADMIN = "/api/v1/admin/products";
    static final Path UPLOADS = Path.of("build/test-uploads").toAbsolutePath().normalize();

    @Autowired MockMvc mvc;
    @Autowired ProductRepository productRepository;

    @BeforeEach
    void clean() {
        productRepository.deleteAll();
    }

    private static String productJson(String name, String sku, String price, int stock, String options) {
        return """
                {"name":"%s","description":"A description","shortDescription":"Short",
                 "variants":[{"sku":"%s","price":%s,"stockQuantity":%d,"optionValues":%s}]}
                """.formatted(name, sku, price, stock, options);
    }

    private static String variantJson(String sku, String price, int stock, String options) {
        return "{\"sku\":\"%s\",\"price\":%s,\"stockQuantity\":%d,\"optionValues\":%s}".formatted(sku, price, stock, options);
    }

    private String create(String name, String sku, int stock) throws Exception {
        return mvc.perform(post(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, sku, "10.00", stock, "{\"size\":\"M\"}")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    private static long id(String json, String path) {
        Object v = JsonPath.read(json, path);

        if (v instanceof List<?> l) {
            v = l.get(0);
        }

        return ((Number) v).longValue();
    }

    private ResultActions upload(long productId, Long variantId, byte[] bytes) throws Exception {
        var req = multipart(ADMIN + "/" + productId + "/images")
                .file(new MockMultipartFile("file", "photo.png", "image/png", bytes));

        if (variantId != null) {
            req.param("variantId", variantId.toString());
        }

        return mvc.perform(req);
    }

    private static Path fileOf(String url) {
        return UPLOADS.resolve(url.substring("/media/".length()));
    }

    @Test
    void productAndVariantLifecycle() throws Exception {
        String created = create("Blue T-Shirt", "TS-M", 10);
        long pid = id(created, "$.data.id");
        String slug = JsonPath.read(created, "$.data.slug");
        assertThat(slug).matches("blue-t-shirt-[0-9a-f]{8}");

        String url = ADMIN + "/" + pid + "/variants";
        String withTwo = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content(variantJson("TS-L", "12.00", 2, "{\"size\":\"L\"}")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.variants.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        long variantL = id(withTwo, "$.data.variants[?(@.sku=='TS-L')].id");

        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(variantJson("X1", "1.00", 1, "{\"size\":\"M\"}")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("Duplicate")));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(variantJson("X2", "1.00", 1, "{\"color\":\"red\"}")))
                .andExpect(status().isBadRequest());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(variantJson("TS-M", "1.00", 1, "{\"size\":\"XL\"}")))
                .andExpect(status().isConflict());

        mvc.perform(patch(ADMIN + "/" + pid).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Renamed\"}"))
                .andExpect(jsonPath("$.data.name").value("Renamed"))
                .andExpect(jsonPath("$.data.description").value("A description"))
                .andExpect(jsonPath("$.data.slug").value(slug));
        mvc.perform(patch(url + "/" + variantL).contentType(MediaType.APPLICATION_JSON).content("{\"price\":13.5}"))
                .andExpect(jsonPath("$.data.variants[?(@.sku=='TS-L')].price").value(13.5));
        mvc.perform(patch(url + "/" + variantL).contentType(MediaType.APPLICATION_JSON).content("{\"sku\":\"TS-M\"}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/v1/products/" + slug)).andExpect(jsonPath("$.data.id").value(pid));
        mvc.perform(get("/api/v1/products")).andExpect(jsonPath("$.data.length()").value(1));

        mvc.perform(delete(url + "/" + variantL)).andExpect(status().isNoContent());
        mvc.perform(get(ADMIN + "/" + pid)).andExpect(jsonPath("$.data.variants.length()").value(1));

        long lastVariant = id(mvc.perform(get(ADMIN + "/" + pid)).andReturn().getResponse().getContentAsString(),
                "$.data.variants[0].id");

        mvc.perform(delete(url + "/" + lastVariant)).andExpect(status().isBadRequest());

        mvc.perform(delete(ADMIN + "/" + pid)).andExpect(status().isNoContent());
        mvc.perform(get(ADMIN + "/" + pid)).andExpect(status().isNotFound());
        create("Again", "TS-M", 1);
    }

    @Test
    void createValidationAndConflicts() throws Exception {
        create("First", "DUP", 1);

        mvc.perform(post(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Second", "DUP", "1.00", 1, "{\"size\":\"M\"}")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("SKU already exists: DUP"));
        mvc.perform(post(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("", "S", "-5", 1, "{\"size\":\"M\"}")))
                .andExpect(status().isBadRequest());
        mvc.perform(get(ADMIN + "/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/products")).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void imageLifecycleIncludingVariantDeletion() throws Exception {
        String created = create("Shirt", "IMG-M", 5);
        long pid = id(created, "$.data.id");

        String withTwo = mvc.perform(post(ADMIN + "/" + pid + "/variants").contentType(MediaType.APPLICATION_JSON)
                        .content(variantJson("IMG-L", "12.00", 2, "{\"size\":\"L\"}")))
                .andReturn().getResponse().getContentAsString();

        long variantL = id(withTwo, "$.data.variants[?(@.sku=='IMG-L')].id");

        byte[] bytes = png(12, 8);
        String general = upload(pid, null, bytes).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.primary").value(true))
                .andReturn().getResponse().getContentAsString();

        String generalUrl = JsonPath.read(general, "$.data.url");
        assertThat(generalUrl).matches("/media/products/%d/[0-9a-f-]{36}\\.png".formatted(pid));
        assertThat(fileOf(generalUrl)).exists().hasBinaryContent(bytes);
        mvc.perform(get(generalUrl)).andExpect(status().isOk()).andExpect(content().bytes(bytes))
                .andExpect(header().string("Cache-Control", containsString("immutable")))
                .andExpect(header().string("Cache-Control", containsString("max-age=2592000")));

        String own = upload(pid, variantL, png(6, 6)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.primary").value(false)).andReturn().getResponse().getContentAsString();
        long ownId = id(own, "$.data.id");
        String ownUrl = JsonPath.read(own, "$.data.url");
        mvc.perform(patch(ADMIN + "/" + pid + "/images/" + ownId + "/primary")).andExpect(status().isOk());

        mvc.perform(delete(ADMIN + "/" + pid + "/variants/" + variantL)).andExpect(status().isNoContent());
        assertThat(fileOf(ownUrl)).doesNotExist();
        mvc.perform(get(ADMIN + "/" + pid))
                .andExpect(jsonPath("$.data.images.length()").value(1))
                .andExpect(jsonPath("$.data.images[0].url").value(generalUrl))
                .andExpect(jsonPath("$.data.images[0].primary").value(true));

        mvc.perform(delete(ADMIN + "/" + pid)).andExpect(status().isNoContent());
        assertThat(fileOf(generalUrl)).doesNotExist();
    }

    @Test
    void invalidImageUploadsAreRejectedAndLeaveNoFiles() throws Exception {
        long pid = id(create("Shirt", "BAD-M", 1), "$.data.id");
        long otherVariant = id(create("Other", "BAD-O", 1), "$.data.variants[0].id");

        upload(pid, null, "just text".getBytes()).andExpect(status().isBadRequest());
        upload(pid, null, new byte[0]).andExpect(status().isBadRequest());
        upload(pid, null, png(6001, 1)).andExpect(status().isBadRequest());
        upload(pid, otherVariant, png(5, 5)).andExpect(status().isBadRequest());
        upload(999_999L, null, png(5, 5)).andExpect(status().isNotFound());

        assertThat(UPLOADS.resolve("products/" + pid)).doesNotExist();
    }

    @Test
    void internalReservationIsAllOrNothing() throws Exception {
        String created = create("Shirt", "INV-M", 5);
        String withTwo = mvc.perform(post(ADMIN + "/" + id(created, "$.data.id") + "/variants")
                        .contentType(MediaType.APPLICATION_JSON).content(variantJson("INV-L", "12.00", 1, "{\"size\":\"L\"}")))
                .andReturn().getResponse().getContentAsString();
        long m = id(withTwo, "$.data.variants[?(@.sku=='INV-M')].id");
        long l = id(withTwo, "$.data.variants[?(@.sku=='INV-L')].id");

        mvc.perform(post("/internal/variants/reserve").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"variantId\":%d,\"quantity\":2},{\"variantId\":%d,\"quantity\":2}]".formatted(m, l)))
                .andExpect(status().isConflict());
        mvc.perform(get("/internal/variants").param("ids", m + "," + l))
                .andExpect(jsonPath("$[?(@.variantId==%d)].stockQuantity".formatted(m)).value(5))   // rolled back
                .andExpect(jsonPath("$[?(@.variantId==%d)].stockQuantity".formatted(l)).value(1));

        mvc.perform(post("/internal/variants/reserve").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"variantId\":%d,\"quantity\":2}]".formatted(m))).andExpect(status().isNoContent());
        mvc.perform(post("/internal/variants/release").contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"variantId\":%d,\"quantity\":1}]".formatted(m))).andExpect(status().isNoContent());
        mvc.perform(get("/internal/variants").param("ids", String.valueOf(m)))
                .andExpect(jsonPath("$[0].stockQuantity").value(4));
    }
}