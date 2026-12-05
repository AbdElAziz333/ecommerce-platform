package com.aziz.order.dto.request;

import com.aziz.order.util.exception.ApiException;

public record CartOwner(Long userId, String guestId) {
    public CartOwner {
        if (userId == null && (guestId == null || guestId.isBlank())) {
            throw ApiException.badRequest("Missing user or guest identity");
        }
    }

    public boolean isUser() {
        return userId != null;
    }
}