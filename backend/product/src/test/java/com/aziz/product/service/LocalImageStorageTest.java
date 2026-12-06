package com.aziz.product.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalImageStorageTest {

    @TempDir
    Path tmp;

    Path root;
    LocalImageStorage storage;

    @BeforeEach
    void setUp() throws IOException {
        root = tmp.resolve("uploads");
        storage = new LocalImageStorage(root.toString(), "/media");
    }

    @Test
    void storesAndDeletesFilesInNestedDirectories() throws IOException {
        assertThat(root).isDirectory();

        storage.store("products/1/a.png", new byte[]{1, 2, 3}, "image/png");
        assertThat(Files.readAllBytes(root.resolve("products/1/a.png"))).containsExactly(1, 2, 3);

        storage.delete("products/1/a.png");
        assertThat(root.resolve("products/1/a.png")).doesNotExist();
        assertThatCode(() -> storage.delete("missing.png")).doesNotThrowAnyException();
    }

    @Test
    void urlForPrefixesBaseUrl() {
        assertThat(storage.urlFor("products/1/a.png")).isEqualTo("/media/products/1/a.png");
    }

    @Test
    void keysCannotEscapeTheRoot() {
        assertThatThrownBy(() -> storage.store("../evil.txt", new byte[]{1}, "image/png"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.delete("a/../../evil.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(tmp.resolve("evil.txt").toString(), new byte[]{1}, "image/png"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}