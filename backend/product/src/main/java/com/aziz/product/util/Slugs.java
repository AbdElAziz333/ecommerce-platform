package com.aziz.product.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

public final class Slugs {
    private static final int MAX_BASE_LENGTH = 80;

    private Slugs() {}

    /** "Blue T-Shirt" -> "blue-t-shirt-3f9a1c2e". The random suffix keeps slugs unique; the DB constraint is the safety net. */
    public static String from(String name) {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")           // strip accents
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")      // anything else becomes a single hyphen
                .replaceAll("^-|-$", "");

        if (base.length() > MAX_BASE_LENGTH) {
            base = base.substring(0, MAX_BASE_LENGTH).replaceAll("-+$", "");
        }

        if (base.isEmpty()) base = "product";       // name was all symbols or non-latin

        return base + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}