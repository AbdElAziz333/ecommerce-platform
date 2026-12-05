package com.aziz.product.service;

import com.aziz.product.dto.response.ImageDto;
import com.aziz.product.model.Product;
import com.aziz.product.model.ProductImage;
import com.aziz.product.repository.ProductImageRepository;
import com.aziz.product.repository.ProductRepository;
import com.aziz.product.util.exceptions.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductImageService {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMAGES_PER_PRODUCT = 10;
    private static final int MAX_DIMENSION = 6000;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ImageStorage storage;

    @Transactional
    public ImageDto upload(Long productId, Long variantId, MultipartFile file) {
        Product product = products.findById(productId)
                .orElseThrow(() -> ApiException.notFound("Product not found: " + productId));

        if (variantId != null && product.getVariants().stream().noneMatch(v -> v.getId().equals(variantId))) {
            throw ApiException.badRequest("Variant does not belong to this product");
        }

        if (file.isEmpty() || file.getSize() > MAX_SIZE) {
            throw ApiException.badRequest("File must be between 1 byte and 5 MB");
        }

        int count = images.countByProductId(productId);

        if (count >= MAX_IMAGES_PER_PRODUCT) {
            throw ApiException.badRequest("Image limit reached (" + MAX_IMAGES_PER_PRODUCT + ")");
        }

        byte[] bytes = readBytes(file);
        String contentType = detectType(bytes);

        if (contentType == null) {
            throw ApiException.badRequest("Only JPEG, PNG and WebP are supported");
        }

        validateDecodable(bytes);

        String key = "products/%d/%s.%s".formatted(productId, UUID.randomUUID(), EXTENSIONS.get(contentType));
        storage.store(key, bytes, contentType);
        afterTransaction(false, () -> deleteQuietly(key));

        ProductImage image = images.save(new ProductImage(product, variantId, key, contentType,
                bytes.length, images.findMaxSortOrder(productId) + 1, count == 0));

        return ImageDto.from(image, storage::urlFor);
    }

    @Transactional
    public ImageDto setPrimary(Long productId, Long imageId) {
        ProductImage target = findImage(productId, imageId);

        if (!target.isPrimary()) {
            images.findByProductIdAndPrimaryTrue(productId).ifPresent(i -> i.setPrimary(false));
            images.flush();
            target.setPrimary(true);
        }

        return ImageDto.from(target, storage::urlFor);
    }

    @Transactional
    public void delete(Long productId, Long imageId) {
        ProductImage image = findImage(productId, imageId);
        String key = image.getStorageKey();

        images.delete(image);
        images.flush();

        if (image.isPrimary()) {
            images.findFirstByProductIdOrderBySortOrderAsc(productId).ifPresent(i -> i.setPrimary(true));
        }

        deleteFilesAfterCommit(List.of(key));
    }

    public void deleteFilesAfterCommit(Collection<String> keys) {
        if (!keys.isEmpty()) {
            afterTransaction(true, () -> keys.forEach(this::deleteQuietly));
        }
    }

    private static void afterTransaction(boolean ifCommitted, Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if ((status == STATUS_COMMITTED) == ifCommitted){
                    action.run();
                }
            }
        });
    }

    private ProductImage findImage(Long productId, Long imageId) {
        return images.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> ApiException.notFound("Image not found: " + imageId));
    }

    private void deleteQuietly(String key) {
        try {
            storage.delete(key);
        } catch (RuntimeException e) {
            log.warn("Could not delete stored file {}", key, e);
        }
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void validateDecodable(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw ApiException.badRequest("Unreadable image");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                if (reader.getWidth(0) > MAX_DIMENSION || reader.getHeight(0) > MAX_DIMENSION) {
                    throw ApiException.badRequest("Image dimensions exceed " + MAX_DIMENSION + "px");
                }

                reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw ApiException.badRequest("Corrupt image");
        }
    }

    /** The content type from the file's first bytes, or null if unsupported. */
    private static String detectType(byte[] b) {
        if (matches(b, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }

        if (matches(b, 0, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }

        if (matches(b, 0, 'R', 'I', 'F', 'F') && matches(b, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }

        return null;
    }

    private static boolean matches(byte[] b, int offset, int... expected) {
        if (b.length < offset + expected.length) {
            return false;
        }

        for (int i = 0; i < expected.length; i++) {
            if ((b[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }

        return true;
    }
}