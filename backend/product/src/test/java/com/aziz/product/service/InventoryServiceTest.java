package com.aziz.product.service;

import com.aziz.product.dto.request.StockChange;
import com.aziz.product.dto.response.VariantInfo;
import com.aziz.product.model.Product;
import com.aziz.product.repository.ProductVariantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static com.aziz.product.TestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.CONFLICT;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {
    @InjectMocks
    InventoryService service;

    @Mock
    ProductVariantRepository repository;

    @Mock
    ImageStorage storage;

    @Test
    void find_prefersVariantImageThenPrimary() {
        Product p = createProduct(1L, "Shirt",
                createVariant(1L, "A", "10.00", 5, opts("size", "S")),
                createVariant(2L, "B", "10.00", 5, opts("size", "M")));
        createImage(1L, p, 1L, "own.png", false, 0);
        createImage(2L, p, null, "primary.png", true, 1);
        when(repository.findAllByIdIn(List.of(1L, 2L))).thenReturn(p.getVariants());
        when(storage.urlFor(anyString())).thenAnswer(i -> "/media/" + i.getArgument(0));

        List<VariantInfo> result = service.find(List.of(1L, 2L));

        assertThat(result).extracting(VariantInfo::imageUrl).containsExactly("/media/own.png", "/media/primary.png");
        assertThat(result.get(0).productName()).isEqualTo("Shirt");
    }

    @Test
    void find_imageUrlIsNullWithoutUsableImage() {
        Product p = createProduct(1L, "Shirt", createVariant(1L, "A", "10.00", 5, opts("size", "S")));
        createImage(1L, p, 99L, "other-variant.png", false, 0);
        when(repository.findAllByIdIn(List.of(1L))).thenReturn(p.getVariants());

        assertThat(service.find(List.of(1L))).singleElement().extracting(VariantInfo::imageUrl).isNull();
    }

    @Test
    void reserve_decrementsInVariantIdOrder() {
        when(repository.decrementStock(anyLong(), anyInt())).thenReturn(1);

        service.reserve(List.of(new StockChange(3L, 5), new StockChange(1L, 2), new StockChange(2L, 1)));

        InOrder order = inOrder(repository);
        order.verify(repository).decrementStock(1L, 2);
        order.verify(repository).decrementStock(2L, 1);
        order.verify(repository).decrementStock(3L, 5);
    }

    @Test
    void reserve_conflictOnInsufficientStockAndStopsThere() {
        when(repository.decrementStock(1L, 1)).thenReturn(0);

        assertApi(CONFLICT, "Insufficient stock for variant 1",
                () -> service.reserve(List.of(new StockChange(2L, 1), new StockChange(1L, 1))));
        verify(repository, never()).decrementStock(eq(2L), anyInt());
    }

    @Test
    void release_incrementsInVariantIdOrder() {
        service.release(List.of(new StockChange(5L, 2), new StockChange(4L, 1)));

        InOrder order = inOrder(repository);
        order.verify(repository).incrementStock(4L, 1);
        order.verify(repository).incrementStock(5L, 2);
    }
}