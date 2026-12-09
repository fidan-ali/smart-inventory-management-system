package com.inventory.management.auth.dto;

import com.inventory.management.user.dto.UserResponse;

import java.time.Instant;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, Instant expiresAt, UserResponse user) {
}
