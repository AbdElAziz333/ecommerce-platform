package com.aziz.product.service;

public interface ImageStorage {
    void store(String key, byte[] data, String contentType);
    void delete(String key);
    String urlFor(String key);
}