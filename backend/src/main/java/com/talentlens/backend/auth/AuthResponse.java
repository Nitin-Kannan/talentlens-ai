package com.talentlens.backend.auth;

import com.talentlens.backend.user.UserResponse;

import java.time.Instant;

public record AuthResponse(String token, Instant expiresAt, UserResponse user) {
}
