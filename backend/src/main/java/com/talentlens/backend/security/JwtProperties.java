package com.talentlens.backend.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@ConfigurationProperties(prefix = "talentlens.jwt")
public record JwtProperties(String secret, Duration expiry) {
    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("talentlens.jwt.secret must be at least 32 bytes long");
        }
        if (expiry == null) {
            expiry = Duration.ofHours(2);
        }
    }
}
