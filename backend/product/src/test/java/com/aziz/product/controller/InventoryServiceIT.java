package com.aziz.product.controller;

import com.aziz.product.TestcontainersConfig;
import com.aziz.product.dto.request.StockChange;
import com.aziz.product.model.Product;
import com.aziz.product.model.ProductVariant;
import com.aziz.product.repository.ProductRepository;
import com.aziz.product.repository.ProductVariantRepository;
import com.aziz.product.service.InventoryService;
import com.aziz.product.util.exceptions.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static com.aziz.product.TestData.createProduct;
import static com.aziz.product.TestData.createVariant;
import static com.aziz.product.TestData.opts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = {"eureka.client.enabled=false", "storage.local.path=build/test-uploads"})
class InventoryServiceIT {

    @Autowired
    InventoryService inventory;

    @Autowired
    ProductRepository products;

    @Autowired
    ProductVariantRepository variants;

    @BeforeEach
    void clean() {
        products.deleteAll();
    }

    private List<Long> seed(int... stocks) {
        ProductVariant[] vs = new ProductVariant[stocks.length];

        for (int i = 0; i < stocks.length; i++) {
            vs[i] = createVariant(null, "SKU-" + UUID.randomUUID(), "10.00", stocks[i], opts("n", "v" + i));
        }

        Product p = createProduct(null, "Seeded", vs);
        products.saveAndFlush(p);
        return p.getVariants().stream().map(ProductVariant::getId).toList();
    }

    private int stock(long id) {
        return variants.findById(id).orElseThrow().getStockQuantity();
    }

    @Test
    void concurrentReservationsNeverOversell() throws Exception {
        long id = seed(10).get(0);
        int threads = 25;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Future<Void>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                start.await();

                try {
                    inventory.reserve(List.of(new StockChange(id, 1)));
                    ok.incrementAndGet();
                } catch (ApiException e) {
                    rejected.incrementAndGet();
                }

                return null;
            }));
        }
        start.countDown();

        for (Future<Void> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }

        pool.shutdown();

        assertThat(ok.get()).isEqualTo(10);
        assertThat(rejected.get()).isEqualTo(15);
        assertThat(stock(id)).isZero();
    }

    @Test
    void opposingLockOrdersDoNotDeadlock() {
        List<Long> ids = seed(1000, 1000);
        long a = ids.get(0), b = ids.get(1);
        int iterations = 200;

        assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            Future<?> f1 = pool.submit(() -> repeat(iterations, () ->
                    inventory.reserve(List.of(new StockChange(a, 1), new StockChange(b, 1)))));
            Future<?> f2 = pool.submit(() -> repeat(iterations, () ->
                    inventory.reserve(List.of(new StockChange(b, 1), new StockChange(a, 1)))));
            f1.get();
            f2.get();
            pool.shutdown();
        });

        assertThat(stock(a)).isEqualTo(1000 - 2 * iterations);
        assertThat(stock(b)).isEqualTo(1000 - 2 * iterations);
    }

    private static void repeat(int n, Runnable r) {
        for (int i = 0; i < n; i++) r.run();
    }
}