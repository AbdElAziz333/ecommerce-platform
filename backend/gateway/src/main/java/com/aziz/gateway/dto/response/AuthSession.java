package com.aziz.gateway.dto.response;

public record AuthSession(UserDto user, AuthTokens tokens) {}