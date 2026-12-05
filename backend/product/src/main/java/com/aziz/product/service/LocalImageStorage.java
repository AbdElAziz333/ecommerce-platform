package com.aziz.product.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
public class LocalImageStorage implements ImageStorage, WebMvcConfigurer {
    private final Path root;
    private final String baseUrl;

    public LocalImageStorage(@Value("${storage.local.path}") String path,
                             @Value("${storage.local.base-url}") String baseUrl) throws IOException {
        this.root = Path.of(path).toAbsolutePath().normalize();
        this.baseUrl = baseUrl;
        Files.createDirectories(root);
    }

    @Override
    public void store(String key, byte[] data, String contentType) {
        Path target = resolve(key);

        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String urlFor(String key) {
        return baseUrl + "/" + key;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/media/**")
                .addResourceLocations(root.toUri().toString())
                .setCacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic().immutable());
    }

    private Path resolve(String key) {
        Path p = root.resolve(key).normalize();

        if (!p.startsWith(root)) {
            throw new IllegalArgumentException("Invalid key");
        }

        return p;
    }
}