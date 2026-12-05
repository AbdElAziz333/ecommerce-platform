package com.aziz.product.service;

import com.aziz.product.dto.request.StockChange;
import com.aziz.product.dto.response.VariantInfo;
import com.aziz.product.model.ProductImage;
import com.aziz.product.model.ProductVariant;
import com.aziz.product.repository.ProductVariantRepository;
import com.aziz.product.util.exceptions.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InventoryService {
    private final ProductVariantRepository repository;
    private final ImageStorage storage;

    @Transactional(readOnly = true)
    public List<VariantInfo> find(Collection<Long> ids) {
        return repository.findAllByIdIn(ids).stream().map(v -> VariantInfo.from(v, imageUrl(v))).toList();
    }

    /** All-or-nothing: the exception rolls back every decrement made so far. */
    @Transactional
    public void reserve(List<StockChange> changes) {
        for (StockChange c : sorted(changes)) {
            if (repository.decrementStock(c.variantId(), c.quantity()) == 0) {
                throw ApiException.conflict("Insufficient stock for variant " + c.variantId());
            }
        }
    }

    @Transactional
    public void release(List<StockChange> changes) {
        sorted(changes).forEach(c -> repository.incrementStock(c.variantId(), c.quantity()));
    }

    // the variant's own image, else the product's primary image
    private String imageUrl(ProductVariant v) {
        List<ProductImage> images = v.getProduct().getImages();
        return images.stream().filter(i -> v.getId().equals(i.getVariantId())).findFirst()
                .or(() -> images.stream().filter(ProductImage::isPrimary).findFirst())
                .map(i -> storage.urlFor(i.getStorageKey()))
                .orElse(null);
    }

    // consistent lock order avoids deadlocks between concurrent reservations
    private static List<StockChange> sorted(List<StockChange> changes) {
        return changes.stream().sorted(Comparator.comparing(StockChange::variantId)).toList();
    }
}