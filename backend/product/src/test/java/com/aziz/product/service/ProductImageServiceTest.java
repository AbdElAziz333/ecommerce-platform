package com.aziz.product.service;

import com.aziz.product.dto.response.ImageDto;
import com.aziz.product.model.*;
import com.aziz.product.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static com.aziz.product.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED;
import static org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductImageServiceTest {

    @Mock
    ProductRepository products;

    @Mock
    ProductImageRepository images;

    @Mock
    ImageStorage storage;

    @InjectMocks
    ProductImageService service;

    Product product;

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        product = createProduct(1L, "Shirt", createVariant(10L, "SKU-1", "10.00", 5, opts("size", "M")));
        when(products.findById(1L)).thenReturn(Optional.of(product));
        when(images.countByProductId(1L)).thenReturn(0);
        when(images.findMaxSortOrder(1L)).thenReturn(-1);
        when(images.save(any(ProductImage.class))).thenAnswer(i -> i.getArgument(0));
        when(storage.urlFor(anyString())).thenAnswer(i -> "/media/" + i.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private void finishTransaction(int status) {
        new ArrayList<>(TransactionSynchronizationManager.getSynchronizations())
                .forEach((TransactionSynchronization s) -> s.afterCompletion(status));
    }

    private static MockMultipartFile file(byte[] bytes) {
        return new MockMultipartFile("file", "photo.bin", "application/octet-stream", bytes);
    }

    @Test
    void upload_rejectsBadInput() {
        assertApi(NOT_FOUND, "Product not found: 2", () -> service.upload(2L, null, file(png(5, 5))));
        assertApi(BAD_REQUEST, "Variant does not belong", () -> service.upload(1L, 999L, file(png(5, 5))));
        assertApi(BAD_REQUEST, "between 1 byte and 5 MB", () -> service.upload(1L, null, file(new byte[0])));
        assertApi(BAD_REQUEST, "Only JPEG, PNG and WebP", () -> service.upload(1L, null, file("GIF89a....".getBytes())));
        assertApi(BAD_REQUEST, "Corrupt image", () -> service.upload(1L, null, file(Arrays.copyOf(png(20, 20), 45))));
        assertApi(BAD_REQUEST, "exceed 6000px", () -> service.upload(1L, null, file(png(6001, 1))));
        verifyNoInteractions(storage);
    }

    @Test
    void upload_rejectsFilesOver5MB() {
        MultipartFile big = mock(MultipartFile.class);
        when(big.getSize()).thenReturn(5L * 1024 * 1024 + 1);

        assertApi(BAD_REQUEST, "between 1 byte and 5 MB", () -> service.upload(1L, null, big));
    }

    @Test
    void upload_enforcesImageLimit() {
        when(images.countByProductId(1L)).thenReturn(10);
        assertApi(BAD_REQUEST, "Image limit reached (10)", () -> service.upload(1L, null, file(png(5, 5))));
    }

    @Test
    void upload_firstImageIsPrimaryWithSortOrderZero() {
        byte[] bytes = png(10, 10);

        ImageDto dto = service.upload(1L, null, file(bytes));

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storage).store(key.capture(), eq(bytes), eq("image/png"));
        assertThat(key.getValue()).matches("products/1/[0-9a-f-]{36}\\.png");
        ArgumentCaptor<ProductImage> saved = ArgumentCaptor.forClass(ProductImage.class);
        verify(images).save(saved.capture());
        assertThat(saved.getValue().isPrimary()).isTrue();
        assertThat(saved.getValue().getSortOrder()).isZero();
        assertThat(saved.getValue().getSizeBytes()).isEqualTo(bytes.length);
        assertThat(dto.url()).isEqualTo("/media/" + key.getValue());
    }

    @Test
    void upload_laterImageIsNotPrimaryAndGoesLast() {
        when(images.countByProductId(1L)).thenReturn(2);
        when(images.findMaxSortOrder(1L)).thenReturn(4);

        service.upload(1L, 10L, file(jpeg(10, 10)));

        ArgumentCaptor<ProductImage> saved = ArgumentCaptor.forClass(ProductImage.class);
        verify(images).save(saved.capture());
        assertThat(saved.getValue().isPrimary()).isFalse();
        assertThat(saved.getValue().getSortOrder()).isEqualTo(5);
        assertThat(saved.getValue().getVariantId()).isEqualTo(10L);
        assertThat(saved.getValue().getStorageKey()).endsWith(".jpg");
    }

    @Test
    void upload_trustsBytesNotDeclaredContentType() {
        service.upload(1L, null, new MockMultipartFile("file", "a.txt", "text/plain", png(5, 5)));
        verify(storage).store(anyString(), any(byte[].class), eq("image/png"));
    }

    @Test
    void upload_cleansUpStoredFileOnlyOnRollback() {
        service.upload(1L, null, file(png(5, 5)));
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storage).store(key.capture(), any(), any());

        finishTransaction(STATUS_COMMITTED);
        verify(storage, never()).delete(anyString());

        finishTransaction(STATUS_ROLLED_BACK);
        verify(storage).delete(key.getValue());
    }

    @Test
    void setPrimary_movesTheFlagAndIsIdempotent() {
        ProductImage old = createImage(1L, product, null, "a.png", true, 0);
        ProductImage target = createImage(2L, product, null, "b.png", false, 1);
        when(images.findByIdAndProductId(2L, 1L)).thenReturn(Optional.of(target));
        when(images.findByProductIdAndPrimaryTrue(1L)).thenReturn(Optional.of(old));

        service.setPrimary(1L, 2L);
        assertThat(old.isPrimary()).isFalse();
        assertThat(target.isPrimary()).isTrue();
        verify(images, times(1)).flush();

        service.setPrimary(1L, 2L);   // already primary -> no further work
        verify(images, times(1)).flush();
    }

    @Test
    void setPrimary_imageOfAnotherProductIsNotFound() {
        when(images.findByIdAndProductId(2L, 1L)).thenReturn(Optional.empty());
        assertApi(NOT_FOUND, "Image not found: 2", () -> service.setPrimary(1L, 2L));
    }

    @Test
    void delete_primaryPromotesNextAndDeletesFileAfterCommit() {
        ProductImage doomed = createImage(1L, product, null, "a.png", true, 0);
        ProductImage next = createImage(2L, product, null, "b.png", false, 1);
        when(images.findByIdAndProductId(1L, 1L)).thenReturn(Optional.of(doomed));
        when(images.findFirstByProductIdOrderBySortOrderAsc(1L)).thenReturn(Optional.of(next));

        service.delete(1L, 1L);

        verify(images).delete(doomed);
        assertThat(next.isPrimary()).isTrue();
        verify(storage, never()).delete(anyString());
        finishTransaction(STATUS_COMMITTED);
        verify(storage).delete("a.png");
    }

    @Test
    void delete_nonPrimaryDoesNotPromoteAndRollbackKeepsFile() {
        ProductImage doomed = createImage(2L, product, null, "b.png", false, 1);
        when(images.findByIdAndProductId(2L, 1L)).thenReturn(Optional.of(doomed));

        service.delete(1L, 2L);
        finishTransaction(STATUS_ROLLED_BACK);

        verify(images, never()).findFirstByProductIdOrderBySortOrderAsc(anyLong());
        verify(storage, never()).delete(anyString());
    }

    @Test
    void deleteFilesAfterCommit_continuesAfterAFailingDelete() {
        doThrow(new RuntimeException("disk")).when(storage).delete("a");
        service.deleteFilesAfterCommit(List.of("a", "b"));

        finishTransaction(STATUS_COMMITTED);

        verify(storage).delete("b");
    }

    @Test
    void deleteFilesAfterCommit_emptyRegistersNothing() {
        service.deleteFilesAfterCommit(List.of());
        assertThat(TransactionSynchronizationManager.getSynchronizations()).isEmpty();
    }
}